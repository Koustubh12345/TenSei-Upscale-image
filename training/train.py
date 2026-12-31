"""TenSeiNet: our own small 2x upscaler, trained from scratch (no pretrained weights).

    python train.py --minutes 25 --out ../app/src/main/assets/tenseinet_x2.onnx

Training pictures: the sample photos bundled with scikit-image and scikit-learn,
plus line art drawn by this script. Add your own with --photos FOLDER.
"""
import argparse, glob, io, math, random, time
import numpy as np, torch, torch.nn as nn, torch.nn.functional as F
from PIL import Image, ImageDraw, ImageFilter, ImageFont

class TenSeiNet(nn.Module):
    """Predicts only the detail that bilinear upscaling loses."""
    def __init__(self, width=32, depth=6):
        super().__init__()
        self.head = nn.Sequential(nn.Conv2d(3, width, 3, 1, 1), nn.PReLU(width))
        self.body = nn.ModuleList(
            nn.Sequential(nn.Conv2d(width, width, 3, 1, 1), nn.PReLU(width)) for _ in range(depth))
        self.tail = nn.Conv2d(width, 12, 3, 1, 1)
        nn.init.zeros_(self.tail.weight); nn.init.zeros_(self.tail.bias)

    def forward(self, x):
        y = head = self.head(x - 0.5)
        for block in self.body:
            y = y + block(y)
        detail = F.pixel_shuffle(self.tail(y + head), 2)
        base = F.interpolate(x, scale_factor=2.0, mode="bilinear", align_corners=False)
        return base + detail

def photos(folder):
    from skimage import data
    from sklearn.datasets import load_sample_images
    out = []
    for name in ("astronaut", "chelsea", "coffee", "rocket", "immunohistochemistry",
                 "hubble_deep_field", "retina", "camera", "brick", "grass", "gravel", "moon"):
        try:
            out.append(Image.fromarray(getattr(data, name)()).convert("RGB"))
        except Exception as e:
            print("skipped", name, type(e).__name__)
    out += [Image.fromarray(a) for a in load_sample_images().images]
    for path in glob.glob(folder + "/*") if folder else []:
        out.append(Image.open(path).convert("RGB"))
    return out

def drawing(rng, size=384):
    """Anime-like art: flat fills, gradients, dark outlines and thin strokes."""
    s = size * 3
    colour = lambda: tuple(rng.randrange(256) for _ in range(3))
    top, bottom = np.array(colour()), np.array(colour())
    ramp = np.linspace(0, 1, s)[:, None, None]
    im = Image.fromarray(np.broadcast_to(top * (1 - ramp) + bottom * ramp, (s, s, 3)).astype(np.uint8))
    d = ImageDraw.Draw(im)
    point = lambda: (rng.randrange(s), rng.randrange(s))
    ink = lambda: (rng.randrange(60),) * 3 if rng.random() < 0.7 else colour()
    for _ in range(rng.randrange(25, 60)):
        kind, width = rng.randrange(5), rng.randrange(2, 14)
        cx, cy, r = *point(), rng.randrange(15, s // 4)
        if kind == 0:
            d.ellipse((cx - r, cy - r, cx + r, cy + r * rng.uniform(.3, 1.5)), fill=colour(), outline=ink(), width=width)
        elif kind == 1:
            d.polygon([point() if rng.random() < .2 else (cx + rng.randrange(-r, r), cy + rng.randrange(-r, r))
                       for _ in range(rng.randrange(3, 8))], fill=colour(), outline=ink(), width=width)
        elif kind == 2:
            d.line([(cx + rng.randrange(-r, r), cy + rng.randrange(-r, r)) for _ in range(4)], fill=ink(), width=width, joint="curve")
        elif kind == 3:
            for i in range(rng.randrange(6, 20)):
                d.line((cx + i * 9, cy, cx + i * 9 + rng.randrange(-60, 60), cy + rng.randrange(30, 160)), fill=ink(), width=rng.randrange(2, 7))
        else:
            d.text((cx, cy), "".join(rng.choice("TENSEIupscale0123456789") for _ in range(6)),
                   fill=ink(), font=ImageFont.load_default(size=rng.randrange(30, 110)))
    return im.resize((size, size), Image.LANCZOS)

def degrade(hr, rng):
    """Makes the kind of soft, compressed small picture people actually have."""
    im = hr
    if rng.random() < 0.25:
        im = im.filter(ImageFilter.GaussianBlur(rng.uniform(0.2, 0.7)))
    method = rng.choice([Image.BICUBIC, Image.BICUBIC, Image.BILINEAR, Image.BOX, Image.LANCZOS])
    im = im.resize((hr.width // 2, hr.height // 2), method)
    if rng.random() < 0.12:
        a = np.asarray(im, np.float32) + np.random.normal(0, rng.uniform(0.5, 3), (im.height, im.width, 1))
        im = Image.fromarray(a.clip(0, 255).astype(np.uint8))
    if rng.random() < 0.5:
        buf = io.BytesIO(); im.save(buf, "JPEG", quality=rng.randrange(70, 99)); im = Image.open(buf).convert("RGB")
    return im

def tensor(im):
    return torch.from_numpy(np.asarray(im, np.float32).transpose(2, 0, 1) / 255)

def psnr(a, b):
    return -10 * math.log10(float(((a.clamp(0, 1) - b) ** 2).mean()) + 1e-12)

def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--minutes", type=float, default=25)
    ap.add_argument("--photos", default="")
    ap.add_argument("--out", default="tenseinet_x2.onnx")
    ap.add_argument("--resume", default="", help="continue from a saved .pt file")
    ap.add_argument("--lr", type=float, default=2e-3)
    args = ap.parse_args()
    rng = random.Random(7); np.random.seed(7); torch.manual_seed(7)

    real = photos(args.photos)
    held = [real.pop(2), real.pop(-1)] + [drawing(random.Random(999 + i), 256) for i in range(2)]
    validation = []
    for i, im in enumerate(held):
        im = im.crop((0, 0, min(im.width, 384) // 2 * 2, min(im.height, 384) // 2 * 2))
        buf = io.BytesIO(); im.resize((im.width // 2, im.height // 2), Image.BICUBIC).save(buf, "JPEG", quality=85)
        validation.append((tensor(Image.open(buf).convert("RGB"))[None], tensor(im)[None]))

    size, pool = 96, []
    art = [drawing(rng) for _ in range(250)]
    for i in range(14000):
        source = rng.choice(art) if i % 5 < 2 else rng.choice(real)
        scale = rng.choice([1.0, 1.0, 0.75, 0.5])
        if min(source.size) * scale < size + 2:
            scale = 1.0
        side = int(size / scale)
        x, y = rng.randrange(source.width - side + 1), rng.randrange(source.height - side + 1)
        hr = source.crop((x, y, x + side, y + side)).resize((size, size), Image.LANCZOS)
        if rng.random() < 0.5: hr = hr.transpose(Image.FLIP_LEFT_RIGHT)
        if rng.random() < 0.5: hr = hr.transpose(Image.ROTATE_90)
        pool.append((tensor(degrade(hr, rng)), tensor(hr)))
    lows = torch.stack([p[0] for p in pool]); highs = torch.stack([p[1] for p in pool])

    net = TenSeiNet()
    if args.resume:
        net.load_state_dict(torch.load(args.resume, weights_only=True))
    print("parameters", sum(p.numel() for p in net.parameters()), flush=True)
    opt = torch.optim.Adam(net.parameters(), lr=2e-3)
    start, step, best = time.time(), 0, 0
    while True:
        progress = (time.time() - start) / (args.minutes * 60)
        if progress >= 1: break
        for group in opt.param_groups:
            group["lr"] = 1e-5 + args.lr * 0.5 * (1 + math.cos(math.pi * progress)) * min(1, (step + 1) / 200)
        index = torch.randint(0, len(pool), (16,))
        out, target = net(lows[index]), highs[index]
        loss = (out - target).abs().mean()
        loss = loss + 0.2 * ((out.diff(dim=2) - target.diff(dim=2)).abs().mean()
                             + (out.diff(dim=3) - target.diff(dim=3)).abs().mean())
        opt.zero_grad(); loss.backward(); opt.step(); step += 1
        if step % 500 == 0:
            with torch.no_grad():
                ours = np.mean([psnr(net(a), b) for a, b in validation])
                plain = np.mean([psnr(F.interpolate(a, scale_factor=2, mode="bicubic", align_corners=False), b) for a, b in validation])
            print(f"step {step}  loss {loss.item():.4f}  ours {ours:.2f} dB  bicubic {plain:.2f} dB", flush=True)
            torch.save(net.state_dict(), "tenseinet_x2.pt")
    torch.save(net.state_dict(), "tenseinet_x2.pt")
    torch.onnx.export(net.eval(), torch.rand(1, 3, 64, 64), args.out, input_names=["input"], output_names=["output"],
                      dynamic_axes={"input": {2: "h", 3: "w"}, "output": {2: "H", 3: "W"}}, opset_version=17, dynamo=False)
    print("saved", args.out, "after", step, "steps")

if __name__ == "__main__":
    main()

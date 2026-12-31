# TenSeiNet

A small 2x upscaling network (about 60k parameters), trained from scratch with `train.py`.

Training pictures: procedurally drawn art, the sample images bundled with scikit-image,
and the two sample photos from scikit-learn (`china.jpg`, `flower.jpg`, CC BY 2.0).

Retrain on your own pictures: `python train.py --photos FOLDER --minutes 120`.
The app loads `app/src/main/assets/tenseinet_x2.onnx`.

The app also nudges each output so that shrinking it again gives back the input, which keeps
colour and texture close to the original.

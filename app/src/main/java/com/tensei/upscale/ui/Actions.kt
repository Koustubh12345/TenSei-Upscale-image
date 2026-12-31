package com.tensei.upscale.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.tensei.upscale.AppViewModel
import com.tensei.upscale.data.HistoryItem

@Composable
fun rememberSaver(vm: AppViewModel): (HistoryItem) -> Unit {
    val context = LocalContext.current
    var waiting by remember { mutableStateOf<HistoryItem?>(null) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val item = waiting
        if (granted && item != null) vm.save(item)
        else vm.notice = "Storage permission is needed to save"
    }
    return { item ->
        if (Build.VERSION.SDK_INT < 29 &&
            context.checkSelfPermission(Manifest.permission.WRITE_EXTERNAL_STORAGE) != PackageManager.PERMISSION_GRANTED
        ) {
            waiting = item
            permission.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        } else {
            vm.save(item)
        }
    }
}

fun share(context: Context, vm: AppViewModel, item: HistoryItem) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", vm.historyStore.result(item))
    val send = Intent(Intent.ACTION_SEND)
        .setType(if (item.fileName.endsWith("png")) "image/png" else "image/jpeg")
        .putExtra(Intent.EXTRA_STREAM, uri)
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    context.startActivity(Intent.createChooser(send, "Share picture"))
}

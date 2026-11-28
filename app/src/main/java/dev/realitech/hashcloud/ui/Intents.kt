package dev.realitech.hashcloud.ui

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import dev.realitech.hashcloud.data.CloudFile
import java.io.File

private fun Context.uriFor(blob: File) = FileProvider.getUriForFile(this, "$packageName.files", blob)

/** Returns false when nothing on the device can view the file. */
fun Context.openFile(file: CloudFile, blob: File): Boolean = try {
    startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uriFor(blob), file.mime)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),
    )
    true
} catch (e: ActivityNotFoundException) {
    false
}

fun Context.shareFile(file: CloudFile, blob: File) {
    val send = Intent(Intent.ACTION_SEND)
        .setType(file.mime)
        .putExtra(Intent.EXTRA_STREAM, uriFor(blob))
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    startActivity(Intent.createChooser(send, null))
}

fun Context.shareText(text: String) {
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    startActivity(Intent.createChooser(send, null))
}

package com.lockedin.morning.ui.main

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.widget.Toast
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Opens the share sheet with this picture. The phone makes the file; you choose where it goes. */
internal suspend fun sharePng(ctx: Context, b: Bitmap, name: String, title: String) {
    try {
        val f = withContext(Dispatchers.IO) {
            File(File(ctx.cacheDir, "share").apply { mkdirs() }, "$name.png").also { file -> file.outputStream().use { b.compress(Bitmap.CompressFormat.PNG, 100, it) } }
        }
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.files", f)
        val i = Intent(Intent.ACTION_SEND).setType("image/png").putExtra(Intent.EXTRA_STREAM, uri).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        i.clipData = android.content.ClipData.newRawUri("", uri)
        ctx.startActivity(Intent.createChooser(i, title).putExtra(Intent.EXTRA_EXCLUDE_COMPONENTS, arrayOf(ComponentName(ctx, MainActivity::class.java))))
    } catch (x: Exception) {
        Toast.makeText(ctx, "Could not share: ${x.message}", Toast.LENGTH_SHORT).show()
    }
}

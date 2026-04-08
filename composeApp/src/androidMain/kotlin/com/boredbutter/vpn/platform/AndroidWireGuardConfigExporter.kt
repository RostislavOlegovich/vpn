package com.boredbutter.vpn.platform

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import androidx.core.content.FileProvider
import java.io.File

class AndroidWireGuardConfigExporter(
    private val context: Context,
) : WireGuardConfigExporter {
    override fun copyConfig(label: String, configText: String) {
        val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        clipboard.setPrimaryClip(ClipData.newPlainText(label, configText))
    }

    override fun exportConfig(label: String, configText: String): String {
        val exportDir = File(context.cacheDir, "wireguard").apply {
            mkdirs()
        }
        val exportFile = File(exportDir, "${label.asFileName()}.conf").apply {
            writeText(configText)
        }
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            exportFile,
        )
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, exportFile.name)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            clipData = ClipData.newUri(context.contentResolver, exportFile.name, uri)
        }
        val chooserIntent = Intent.createChooser(shareIntent, "Export WireGuard config").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(chooserIntent)
        return "Config file prepared. Share or save ${exportFile.name}, then import that file in WireGuard."
    }

    private fun String.asFileName(): String =
        lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "wireguard" }
}

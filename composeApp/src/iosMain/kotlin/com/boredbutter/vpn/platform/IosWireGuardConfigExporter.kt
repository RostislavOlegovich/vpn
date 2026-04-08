package com.boredbutter.vpn.platform

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.convert
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.usePinned
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSUserDomainMask
import platform.UIKit.UIPasteboard
import platform.posix.fclose
import platform.posix.fopen
import platform.posix.fwrite

@OptIn(ExperimentalForeignApi::class)
class IosWireGuardConfigExporter : WireGuardConfigExporter {
    override fun copyConfig(label: String, configText: String) {
        UIPasteboard.generalPasteboard.string = configText
    }

    override fun exportConfig(label: String, configText: String): String {
        val fileName = "${label.asFileName()}.conf"
        val documentsPath = NSSearchPathForDirectoriesInDomains(
            directory = NSDocumentDirectory,
            domainMask = NSUserDomainMask,
            expandTilde = true,
        ).firstOrNull() as? String
            ?: error("Unable to locate the app Documents directory.")
        val filePath = "$documentsPath/$fileName"
        writeTextFile(filePath, configText)
        return "Saved $fileName to the app Files folder. In WireGuard, import it from Files > On My iPhone."
    }

    private fun String.asFileName(): String =
        lowercase()
            .replace(Regex("[^a-z0-9._-]+"), "-")
            .trim('-')
            .ifBlank { "wireguard" }

    private fun writeTextFile(path: String, contents: String) {
        val file = fopen(path, "w") ?: error("Unable to open $path for writing.")
        try {
            val bytes = contents.encodeToByteArray()
            bytes.usePinned { pinned ->
                val written = fwrite(
                    pinned.addressOf(0),
                    1.convert(),
                    bytes.size.convert(),
                    file,
                )
                check(written.toLong() == bytes.size.toLong()) {
                    "Unable to fully write the WireGuard config file."
                }
            }
        } finally {
            fclose(file)
        }
    }
}

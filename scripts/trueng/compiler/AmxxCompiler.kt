package su.xash.engine.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import java.io.File
import java.io.IOException
import java.util.UUID

/** Android-compatible AMX Mod X 1.10.0.5488 Pawn compiler. */
internal object AmxxCompiler {
    init { System.loadLibrary("trueng_pawn_compiler") }

    private external fun compileNative(
        source: String, include: String, output: String, log: String
    ): String

    @Synchronized
    fun compile(context: Context, sourceUri: Uri): String {
        val root = AmxxRepository.prepare(context)
        val include = File(root, "scripting/include")
        if (!include.isDirectory || !File(include, "amxmodx.inc").isFile)
            throw IOException("AMXX 1.10 include dosyaları bulunamadı.")

        val sourceName = context.contentResolver.query(
            sourceUri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
        )?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        } ?: "plugin.sma"
        if (!sourceName.endsWith(".sma", ignoreCase = true))
            throw IOException("Derlemek için bir .sma kaynak dosyası seç.")
        val baseName = sourceName.substringBeforeLast('.')
        if (!baseName.matches(Regex("[a-zA-Z0-9_-]{1,120}")))
            throw IOException("Dosya adı yalnızca harf, sayı, - ve _ içerebilir.")

        val workspace = File(context.cacheDir, "pawn-${UUID.randomUUID()}")
        AmxxFiles.mkdir(workspace)
        try {
            val source = File(workspace, "${baseName}.sma")
            val output = File(workspace, "${baseName}.amxx")
            val log = File(workspace, "compiler.log")
            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                source.outputStream().use { AmxxFiles.copy(input, it, AmxxFiles.MAX_CONFIG_BYTES.toLong()) }
            } ?: throw IOException("SMA kaynak dosyası açılamadı.")
            val report = compileNative(source.absolutePath, include.absolutePath, output.absolutePath, log.absolutePath)
            if (!output.isFile || output.length() == 0L)
                return "SMA Compiler 1.10.0.5488 — Derleme başarısız.\n\n$report"

            try {
                AmxxFiles.inspectPlugin(output)
            } catch (validation: IOException) {
                // The compiler may produce a file that fails APK-side validation.
                // Do not hide the actual compiler diagnostics from the user.
                return "SMA Compiler 1.10.0.5488 — AMXX doğrulama hatası.\n" +
                    "Dosya: ${baseName}.amxx (${output.length()} bayt)\n" +
                    "Hata: ${validation.message ?: "Bilinmeyen hata"}\n\n" +
                    "Derleyici çıktısı:\n$report"
            }
            val destination = AmxxFiles.inside(File(root, "plugins"), "${baseName}.amxx")
            AmxxFiles.copyFile(output, destination)
            AmxxFiles.setEnabled(root, "${baseName}.amxx", true)
            return "SMA Compiler 1.10.0.5488 — Başarılı!\n\n${baseName}.amxx kuruldu ve etkinleştirildi. Yeni oyun başlat.\n\n$report"
        } finally { workspace.deleteRecursively() }
    }
}

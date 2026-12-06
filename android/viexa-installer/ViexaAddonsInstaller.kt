package su.xash.engine

import android.content.Context
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.lifecycle.lifecycleScope
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import su.xash.engine.util.GameDataDirectory
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.security.MessageDigest
import java.util.zip.ZipInputStream

/**
 * Viexa user-consented AMXX 1.9 / Metamod-R installer for the FWGS ENGINE.
 *
 * No user-supplied native addons are committed to this public repository.
 * The user selects the tested addons.zip once and the engine's xash game root.
 * This installs addon files only: it does not silently overwrite an existing
 * installation, replace a game DLL, or assume Metamod is already hooked.
 *
 * The same xash/cstrike/addons location is shared by Xash3D and CS16Client.
 */
class ViexaAddonsInstaller(private val activity: AppCompatActivity) {
    private val prefs = activity.getSharedPreferences("viexa_addon_installer", Context.MODE_PRIVATE)
    private var selectedArchive: Uri? = null
    private var useBundledArchive = false

    /**
     * A locally re-signed Viexa APK can carry the user's tested addons.zip as
     * assets/viexa-addons.zip. Public CI intentionally ships no private binaries.
     */
    private fun hasBundledArchive(): Boolean = try {
        activity.assets.open("viexa-addons.zip").use { true }
    } catch (_: IOException) {
        false
    }

    private fun openArchive(): InputStream {
        if (useBundledArchive) return activity.assets.open("viexa-addons.zip")
        val uri = selectedArchive ?: throw IOException("addons.zip secilmedi.")
        return activity.contentResolver.openInputStream(uri)
            ?: throw IOException("addons.zip okunamadi.")
    }

    private val archivePicker = activity.registerForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            selectedArchive = uri
            useBundledArchive = false
            gameRootPicker.launch(null)
        }
    }

    private val gameRootPicker = activity.registerForActivityResult(
        ActivityResultContracts.OpenDocumentTree()
    ) { treeUri ->
        if (treeUri != null) installToGameRoot(treeUri)
    }

    fun offerOnFirstLaunch() {
        if (prefs.getBoolean("prompted", false)) return
        prefs.edit().putBoolean("prompted", true).apply()
        activity.window.decorView.post {
            val bundled = hasBundledArchive()
            val prompt = if (bundled) {
                "Metamod-R 1.3.0.149 ve AMXX 1.9.0.5303 dosyalari " +
                "Viexa APK'sinda hazir. Yalnizca valve/ ve cstrike/ klasorlerini " +
                "iceren xash oyun dizinini secin. Mevcut addons dosyalarina dokunulmaz. " +
                "Metamod ve Zombie Plague'in oyunda calistigi ayrica kontrol edilmelidir."
            } else {
                "Metamod-R ve AMXX 1.9.0.5303 dosyalarini kurmak icin " +
                "once calisan metaX kurulumundan aldiginiz addons.zip dosyasini, " +
                "sonra valve/ ve cstrike/ klasorlerinin bulundugu xash klasorunu secin. " +
                "Mevcut addons klasorune dokunulmaz."
            }
            MaterialAlertDialogBuilder(activity)
                .setTitle("Viexa - AMXX 1.9 kurulumu")
                .setMessage(prompt)
                .setPositiveButton("Kuruluma basla") { _, _ -> start() }
                .setNegativeButton("Simdi degil", null)
                .show()
        }
    }

    /** Also callable from the engine toolbar to retry after cancelling. */
    fun start() {
        selectedArchive = null
        useBundledArchive = hasBundledArchive()
        if (useBundledArchive) gameRootPicker.launch(null)
        else archivePicker.launch(arrayOf("*/*"))
    }

    private fun installToGameRoot(treeUri: Uri) {
        if (!useBundledArchive && selectedArchive == null) return
        activity.lifecycleScope.launch {
            val outcome = withContext(Dispatchers.IO) {
                try {
                    val result = GameDataDirectory.resolve(activity, treeUri)
                    val root = when (result) {
                        is GameDataDirectory.Result.Success -> result.directory
                        is GameDataDirectory.Result.Failure ->
                            throw IOException("Oyun klasoru kullanilamiyor; Xash3D klasor secimindeki izinleri kontrol edin.")
                    }
                    installArchive(root)
                    "Metamod-R + AMXX 1.9 dosyalari cstrike/addons klasorune kuruldu. " +
                        "Oyun motorunun Metamod'u yukledigini meta version ile kontrol edin. " +
                        "Zombie Plague 4.3 eklentisi pakette bulunmuyor."
                } catch (e: Exception) {
                    "Kurulum yapilmadi: " + (e.message ?: e.javaClass.simpleName) +
                        "\nCalisan kurulumunuz korunmustur."
                }
            }
            MaterialAlertDialogBuilder(activity)
                .setTitle("Viexa addons")
                .setMessage(outcome)
                .setPositiveButton(android.R.string.ok, null)
                .show()
        }
    }

    private fun installArchive(root: File) {
        val rootCanonical = root.canonicalFile
        val cstrike = File(rootCanonical, "cstrike").canonicalFile
        val valve = File(rootCanonical, "valve").canonicalFile
        if (!cstrike.path.startsWith(rootCanonical.path + File.separator) ||
            !valve.path.startsWith(rootCanonical.path + File.separator))
            throw IOException("Oyun dizini oyun klasorunun disina yonleniyor.")
        if (!cstrike.isDirectory || !valve.isDirectory)
            throw IOException("Sectiginiz xash klasoru valve/ ve cstrike/ icermeli.")

        val finalAddonDir = File(cstrike, "addons")
        if (finalAddonDir.exists())
            throw IOException(
                "cstrike/addons zaten mevcut. Var olan AMXX/Zombie Plague kurulumu " +
                "bilerek korunuyor. Ayrica bir oyun klasoru kullanin."
            )

        // Verify the exact user-provided, working metaX reference archive
        // BEFORE writing files. Unsupported archives cannot be mistaken for
        // a compatible ARM64 AMXX build.
        val hash = openArchive().use { sha256(it) }
        if (!hash.equals(REFERENCE_SHA256, ignoreCase = true))
            throw IOException("Bu ZIP test edilen addons.zip ile eslesmiyor (SHA-256).")

        val stage = File(cstrike, ".viexa-addons-" + System.nanoTime())
        val extracted = File(stage, "addons")
        if (!extracted.mkdirs())
            throw IOException("Kurulum klasoru olusturulamadi.")

        var fileCount = 0
        var totalBytes = 0L
        try {
            openArchive().use { raw ->
                ZipInputStream(raw.buffered()).use { zip ->
                    while (true) {
                        val entry = zip.nextEntry ?: break
                        val name = entry.name
                        if (name.contains('\\') || !name.startsWith("addons/"))
                            throw IOException("ZIP icinde beklenmeyen bir dosya yolu var.")
                        val relative = name.removePrefix("addons/")
                        if (relative.isEmpty() && entry.isDirectory) {
                            zip.closeEntry()
                            continue
                        }
                        val checkedRelative = if (entry.isDirectory) relative.removeSuffix("/") else relative
                        if (checkedRelative.isEmpty() ||
                            checkedRelative.split('/').any { it.isEmpty() || it == "." || it == ".." })
                            throw IOException("ZIP guvenli olmayan dosya yolu iceriyor.")

                        val target = File(extracted, checkedRelative).canonicalFile
                        if (!target.path.startsWith(extracted.canonicalPath + File.separator))
                            throw IOException("ZIP yolu hedef klasorun disina cikiyor.")
                        if (entry.isDirectory) {
                            if (!target.mkdirs() && !target.isDirectory)
                                throw IOException("Klasor olusturulamadi.")
                        } else {
                            fileCount++
                            if (fileCount > MAX_FILES) throw IOException("ZIP cok fazla dosya iceriyor.")
                            if (!target.parentFile.mkdirs() && !target.parentFile.isDirectory)
                                throw IOException("Klasor olusturulamadi.")
                            FileOutputStream(target).use { output ->
                                val buffer = ByteArray(32768)
                                while (true) {
                                    val count = zip.read(buffer)
                                    if (count < 0) break
                                    totalBytes += count
                                    if (totalBytes > MAX_UNCOMPRESSED_BYTES)
                                        throw IOException("ZIP boyut sinirini asiyor.")
                                    output.write(buffer, 0, count)
                                }
                            }
                        }
                        zip.closeEntry()
                    }
                }
            }

            // The known ARM64 engine hook and AMXX core must be present.
            val required = listOf(
                "metamod/dlls/libmetamod_android_arm64.so",
                "metamod/plugins.ini",
                "amxmodx/dlls/libmm_amxmodx_arm64.so",
                "amxmodx/configs/plugins.ini"
            )
            for (path in required) {
                if (!File(extracted, path).isFile)
                    throw IOException("AMXX referans paketinde eksik dosya: " + path)
            }

            if (finalAddonDir.exists() || !extracted.renameTo(finalAddonDir))
                throw IOException("addons klasoru guvenli sekilde yerine tasinamadi.")

            prefs.edit().putBoolean("installed", true).apply()
        } finally {
            // Remove partial files on failure; never delete existing addons.
            stage.deleteRecursively()
        }
    }

    private fun sha256(stream: InputStream): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val buffer = ByteArray(32768)
        while (true) {
            val count = stream.read(buffer)
            if (count < 0) break
            digest.update(buffer, 0, count)
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    private companion object {
        // SHA-256 of the exact addons.zip supplied by the user.
        const val REFERENCE_SHA256 =
            "c630751cbf8982a31e72485ef74d77554118a871ff90d5dfa33836a2f535f1c7"
        const val MAX_FILES = 2500
        const val MAX_UNCOMPRESSED_BYTES = 128L * 1024 * 1024
    }
}

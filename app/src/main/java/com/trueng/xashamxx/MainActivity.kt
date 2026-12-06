package com.trueng.xashamxx

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.net.Uri
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import androidx.documentfile.provider.DocumentFile

class MainActivity : Activity() {
    private val requestTree = 4101
    private var selectedTree: Uri? = null
    private lateinit var root: LinearLayout
    private lateinit var folderStatus: TextView
    private lateinit var scanStatus: TextView
    private lateinit var runtimeStatus: TextView
    private lateinit var log: TextView

    private val bg = Color.rgb(11, 13, 17)
    private val panel = Color.rgb(25, 29, 37)
    private val red = Color.rgb(255, 69, 69)
    private val white = Color.rgb(242, 244, 248)
    private val muted = Color.rgb(158, 166, 180)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        buildUi()
        appendLog("Prototype initialized. No engine or AMXX binaries are bundled yet.")
    }

    private fun buildUi() {
        val scroll = ScrollView(this).apply { setBackgroundColor(bg) }
        root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(26), dp(20), dp(28))
            setBackgroundColor(bg)
        }
        scroll.addView(root)

        val brand = text("TRUENG", 13f, red, true)
        root.addView(brand)
        root.addView(text("XASH3D AMXX", 29f, white, true).also { it.setPadding(0, dp(4), 0, 0) })
        root.addView(text("ANDROID • ARM64 • DEVELOPER BUILD", 11f, muted, true).also { it.setPadding(0, dp(3), 0, dp(18)) })

        val hero = card()
        hero.addView(text("ENGINE PATCHER", 12f, red, true))
        hero.addView(text("Xash3D klasörünü seç ve mevcut dosyaları kontrol et.", 15f, white, false).apply { setPadding(0, dp(8), 0, dp(12)) })
        val choose = actionButton("XASH3D KLASÖRÜNÜ SEÇ") { openFolderPicker() }
        hero.addView(choose)
        folderStatus = text("Klasör seçilmedi", 12f, muted, false).apply { setPadding(0, dp(10), 0, 0) }
        hero.addView(folderStatus)
        root.addView(hero, matchWrap())

        root.addView(sectionTitle("SYSTEM CHECK"))
        val scan = card()
        scanStatus = text("Henüz tarama yapılmadı", 14f, white, true)
        scan.addView(scanStatus)
        scan.addView(text("Oyun dizini, mod klasörleri ve mevcut yapılandırma dosyaları aranır.", 12f, muted, false).apply { setPadding(0, dp(6), 0, dp(12)) })
        scan.addView(actionButton("DOSYALARI TARA") { scanGameFolder() })
        root.addView(scan, matchWrap())

        root.addView(sectionTitle("AMXX RUNTIME"))
        val runtime = card()
        runtimeStatus = text("NOT INSTALLED", 14f, red, true)
        runtime.addView(runtimeStatus)
        runtime.addView(text("Bu prototip henüz Metamod veya AMX Mod X ikili dosyalarını kurmaz. Android uyumlu motor ve eklenti yükleyici entegrasyonu tamamlanınca bu bölüm etkinleşecek.", 12f, muted, false).apply { setPadding(0, dp(7), 0, 0) })
        root.addView(runtime, matchWrap())

        root.addView(sectionTitle("ACTIVITY LOG"))
        val logCard = card()
        log = text("", 11f, muted, false).apply { typeface = Typeface.MONOSPACE }
        logCard.addView(log)
        root.addView(logCard, matchWrap())

        root.addView(text("TRUENG GAMES • EARLY DEVELOPMENT BUILD", 10f, muted, true).apply {
            gravity = Gravity.CENTER
            setPadding(0, dp(22), 0, 0)
        })
        setContentView(scroll)
    }

    private fun card(): LinearLayout = LinearLayout(this).apply {
        orientation = LinearLayout.VERTICAL
        setPadding(dp(16), dp(16), dp(16), dp(16))
        setBackgroundColor(panel)
    }

    private fun sectionTitle(value: String): TextView = text(value, 11f, muted, true).apply {
        setPadding(dp(2), dp(20), 0, dp(9))
    }

    private fun text(value: String, size: Float, color: Int, bold: Boolean): TextView = TextView(this).apply {
        text = value
        textSize = size
        setTextColor(color)
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun actionButton(label: String, action: () -> Unit): Button = Button(this).apply {
        text = label
        textSize = 12f
        setTextColor(Color.WHITE)
        setBackgroundColor(red)
        isAllCaps = false
        setOnClickListener { action() }
        minHeight = dp(48)
    }

    private fun openFolderPicker() {
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).apply {
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION or Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION)
        }
        startActivityForResult(intent, requestTree)
    }

    @Deprecated("Deprecated by platform; retained for broad Android compatibility")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == requestTree && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            val flags = data.flags and (Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION)
            contentResolver.takePersistableUriPermission(uri, flags)
            selectedTree = uri
            folderStatus.text = "Seçildi: ${uri.lastPathSegment ?: uri}"
            appendLog("Folder permission granted: $uri")
            scanGameFolder()
        }
    }

    private fun scanGameFolder() {
        val uri = selectedTree
        if (uri == null) {
            scanStatus.text = "Önce Xash3D klasörünü seç"
            appendLog("Scan skipped: no folder selected")
            return
        }
        val dir = DocumentFile.fromTreeUri(this, uri)
        if (dir == null || !dir.isDirectory) {
            scanStatus.text = "Klasör okunamadı"
            appendLog("ERROR: selected tree is not accessible")
            return
        }
        val children = dir.listFiles().associateBy { it.name?.lowercase() ?: "" }
        val hasValve = children.containsKey("valve")
        val hasCstrike = children.containsKey("cstrike")
        val hasXash = children.containsKey("xash")
        val details = buildString {
            append("Dizin taraması tamamlandı\n")
            append("• valve/: ${if (hasValve) "bulundu" else "yok"}\n")
            append("• cstrike/: ${if (hasCstrike) "bulundu" else "yok"}\n")
            append("• xash/: ${if (hasXash) "bulundu" else "yok"}\n")
            append("\nBu kontrol yalnızca klasör adlarını doğrular; motorun veya AMXX'in çalıştığını kanıtlamaz.")
        }
        scanStatus.text = if (hasValve || hasCstrike || hasXash) "DİZİN OKUNABİLİYOR" else "OYUN KLASÖRLERİ BULUNAMADI"
        appendLog(details)
    }

    private fun appendLog(message: String) {
        if (!::log.isInitialized) return
        log.append("\n> $message\n")
    }

    private fun matchWrap(): LinearLayout.LayoutParams = LinearLayout.LayoutParams(
        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT
    )

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()
}

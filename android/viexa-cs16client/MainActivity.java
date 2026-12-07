package su.xash.cs16client;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.provider.DocumentsContract;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.HorizontalScrollView;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Viexa's own CS16Client launcher, not a rebranded metaX APK.
 * All four actions work against the user's real cstrike directory.
 *
 * No game content is supplied. The xash game directory needs the user's
 * legally obtained cstrike/ and valve/ data.
 */
public final class MainActivity extends Activity {
    private static final int PICK_GAME = 601;
    private static final int PICK_SMA = 602;
    private static final int NO_ACTION = 0;
    private static final int INSTALL_ADDONS = 1;
    private static final int INSTALL_BOTS = 2;
    private static final int COMPILE = 3;
    private static final String ENGINE = "com.viexa.xash3d.test";

    private final ExecutorService worker = Executors.newSingleThreadExecutor();
    private int nextAction = NO_ACTION;
    private Uri gameTree;
    private TextView status;
    private TextView folderLabel;
    private Button addonsButton;
    private Button botButton;
    private Button compilerButton;
    private Button launchButton;
    private Button safeLaunchButton;
    private ProgressBar progressBar;
    private TextView progressDetail;
    private LinearLayout[] sections = new LinearLayout[4];
    private Button[] sectionButtons = new Button[4];

    private int dp(float n) { return Math.round(n * getResources().getDisplayMetrics().density); }

    private GradientDrawable shape(int color, int border) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(color);
        d.setCornerRadius(dp(14));
        d.setStroke(dp(1), border);
        return d;
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView t = new TextView(this);
        t.setText(value);
        t.setTextSize(size);
        t.setTextColor(color);
        if (bold) t.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return t;
    }

    private Button button(String title, int fill, int foreground, View.OnClickListener click) {
        Button b = new Button(this);
        b.setAllCaps(false);
        b.setText(title);
        b.setTextSize(16);
        b.setTextColor(foreground);
        b.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        b.setBackground(shape(fill, 0xFF363B47));
        b.setOnClickListener(click);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(58));
        p.bottomMargin = dp(12);
        b.setLayoutParams(p);
        return b;
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        setTheme(android.R.style.Theme_Material_NoActionBar);
        getWindow().setStatusBarColor(0xFF0F1016);
        getWindow().setNavigationBarColor(0xFF0F1016);

        String stored = getSharedPreferences("viexa_cs", Context.MODE_PRIVATE)
            .getString("game_tree", null);
        if (stored != null) gameTree = Uri.parse(stored);

        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(0xFF101218);
        LinearLayout main = new LinearLayout(this);
        main.setOrientation(LinearLayout.VERTICAL);
        main.setPadding(dp(20), dp(22), dp(20), dp(25));
        scroll.addView(main);
        setContentView(scroll);

        TextView brand = text("VIEXA", 30, 0xFFFFCB69, true);
        brand.setLetterSpacing(0.11f);
        main.addView(brand);
        TextView sub = text("COUNTER-STRIKE 1.6  |  AMXX 1.9", 12, 0xFF9CA5B4, true);
        LinearLayout.LayoutParams subp = new LinearLayout.LayoutParams(-1, -2);
        subp.bottomMargin = dp(18);
        main.addView(sub, subp);

        folderLabel = text("", 13, 0xFFE3EBF6, false);
        folderLabel.setPadding(dp(13), dp(14), dp(13), dp(14));
        folderLabel.setBackground(shape(0xFF1C202A, 0xFF343B4A));
        LinearLayout.LayoutParams folderp = new LinearLayout.LayoutParams(-1, -2);
        folderp.bottomMargin = dp(14);
        main.addView(folderLabel, folderp);
        updateFolder();

        HorizontalScrollView navScroll = new HorizontalScrollView(this);
        navScroll.setHorizontalScrollBarEnabled(false);
        LinearLayout nav = new LinearLayout(this);
        nav.setOrientation(LinearLayout.HORIZONTAL);
        nav.setPadding(0, 0, 0, dp(10));
        String[] names = {"OYUN", "AMXX / ADDONS", "BOTLAR", "SMA"};
        for (int i = 0; i < names.length; i++) {
            final int section = i;
            Button tab = button(names[i], 0xFF232835, 0xFFC7CFDB, v -> showSection(section));
            tab.setTextSize(12);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(45));
            p.setMargins(0, 0, dp(7), 0);
            tab.setPadding(dp(11), 0, dp(11), 0);
            tab.setLayoutParams(p);
            sectionButtons[i] = tab;
            nav.addView(tab);
        }
        navScroll.addView(nav);
        main.addView(navScroll);

        for (int i = 0; i < sections.length; i++) {
            sections[i] = new LinearLayout(this);
            sections[i].setOrientation(LinearLayout.VERTICAL);
            sections[i].setVisibility(View.GONE);
            sections[i].setPadding(dp(14), dp(15), dp(14), dp(12));
            sections[i].setBackground(shape(0xFF1B202A, 0xFF343B4A));
            main.addView(sections[i], new LinearLayout.LayoutParams(-1, -2));
        }

        // OYUN: only this section starts an Android Activity.
        addHeading(sections[0], "Oyun Baslat", "Oyun motorunun erisim iznini ve dosyalarini baslatmadan once kontrol et.");
        sections[0].addView(button("Oyun Klasorunu Sec", 0xFF303846, Color.WHITE,
            v -> pickGame(NO_ACTION)));
        launchButton = button("LAUNCH  -  Counter-Strike", 0xFF56B487, 0xFF07140F,
            v -> launchGame(false));
        sections[0].addView(launchButton);
        safeLaunchButton = button("Guvenli Baslat  (AMXX kapali)", 0xFF303846, Color.WHITE,
            v -> launchGame(true));
        sections[0].addView(safeLaunchButton);
        sections[0].addView(button("Motoru Ac / Cokme Kayitlari", 0xFF303846, 0xFFFFDF9C,
            v -> openEngine()));
        addNote(sections[0],
            "Ilk Launch'ta Viexa Xash3D dosya erisimi isteyebilir. "
            + "Izin vermeden motor acilmayacak. Guvenli Baslat calisiyor ama "
            + "normal Launch kapaniyorsa sorun AMXX/Metamod zincirinde olabilir.");

        // AMXX: complete addons zip with true per-file progress.
        addHeading(sections[1], "Metamod-R + AMXX 1.9",
            "Gonderdigin 1.172 ogelik addons.zip, cstrike/addons konumuna kurulur.");
        addonsButton = button("Addons'u Kur", 0xFFE0AA4A, 0xFF17191E,
            v -> ensureGameThen(INSTALL_ADDONS));
        sections[1].addView(addonsButton);
        addNote(sections[1], "Mevcut plugin veya plugins.ini dosyalari silinmez. "
            + "Her dosyanin kurulumu, korunan dosya sayisi ve ilerleme asagida gorunur.");

        // Botlar: a distinct repair action.
        addHeading(sections[2], "Bot Paketleri", "E-Bot ve YaPB dosyalarini ayri kontrol et.");
        botButton = button("Bot Paketini Yukle", 0xFFE0AA4A, 0xFF17191E,
            v -> ensureGameThen(INSTALL_BOTS));
        sections[2].addView(botButton);
        addNote(sections[2], "Tam Addons kurulumu botlari da icerir. Bu buton "
            + "yalnizca eksik E-Bot / YaPB dosyalarini tamamlar.");

        // SMA: real ARM64 executable, output to the installed cstrike tree.
        addHeading(sections[3], "SMA Compiler", "Pawn .sma dosyasini derle ve .amxx olarak kaydet.");
        compilerButton = button("SMA Dosyasi Sec ve Derle", 0xFFE0AA4A, 0xFF17191E,
            v -> ensureGameThen(COMPILE));
        sections[3].addView(compilerButton);
        addNote(sections[3], "Derleme cikisi: cstrike/addons/amxmodx/plugins/"
            + "\\nGerekirse dosya adini plugins.ini'ye de eklemelisin.");

        TextView statusTitle = text("ISLEM TAKIBI", 13, 0xFFFFCB69, true);
        LinearLayout.LayoutParams sp = new LinearLayout.LayoutParams(-1, -2);
        sp.topMargin = dp(21);
        sp.bottomMargin = dp(9);
        main.addView(statusTitle, sp);

        progressBar = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        progressBar.setMax(100);
        progressBar.setProgress(0);
        progressBar.setVisibility(View.GONE);
        main.addView(progressBar, new LinearLayout.LayoutParams(-1, dp(11)));

        progressDetail = text("Kurulum baslamadi.", 12, 0xFFFFCB69, false);
        progressDetail.setPadding(0, dp(8), 0, dp(7));
        main.addView(progressDetail);
        status = text("Viexa hazir. Ilk olarak xash klasorunu sec.", 13, 0xFFE4EAF3, false);
        status.setTextIsSelectable(true);
        status.setPadding(dp(14), dp(14), dp(14), dp(15));
        status.setBackground(shape(0xFF1B202A, 0xFF373D4A));
        main.addView(status, new LinearLayout.LayoutParams(-1, -2));

        showSection(0);
        setStatus(getSharedPreferences("viexa_cs", MODE_PRIVATE)
            .getString("last_status", "Hazir. AMXX / ADDONS bolumunde kurulum yapabilirsin."));
    }

    private void addHeading(LinearLayout panel, String title, String sub) {
        TextView heading = text(title, 20, 0xFFF4F6FA, true);
        panel.addView(heading);
        TextView caption = text(sub, 13, 0xFFABB4C3, false);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2);
        p.bottomMargin = dp(16);
        p.topMargin = dp(6);
        panel.addView(caption, p);
    }

    private void addNote(LinearLayout panel, String message) {
        TextView hint = text(message, 12, 0xFF9BA6B8, false);
        hint.setPadding(dp(5), dp(6), dp(5), dp(8));
        panel.addView(hint, new LinearLayout.LayoutParams(-1, -2));
    }

    private void showSection(int which) {
        for (int i = 0; i < sections.length; i++) {
            sections[i].setVisibility(i == which ? View.VISIBLE : View.GONE);
            sectionButtons[i].setBackground(shape(
                i == which ? 0xFFE0AA4A : 0xFF232835,
                i == which ? 0xFFE0AA4A : 0xFF394253));
            sectionButtons[i].setTextColor(i == which ? 0xFF181A21 : 0xFFC7CFDB);
        }
    }

    private void setStatus(String message) {
        if (status != null) runOnUiThread(() -> status.setText(message));
        getSharedPreferences("viexa_cs", MODE_PRIVATE)
            .edit().putString("last_status", message).apply();
    }

    private void updateProgress(int done, int total, String file, int written,
                                int existing, long bytes) {
        if (done != total && done != 0 && done % 8 != 0) return;
        int percent = total == 0 ? 0 : Math.min(100, 100 * done / total);
        String fileLabel = file.length() > 90 ? file.substring(file.length() - 90) : file;
        runOnUiThread(() -> {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setIndeterminate(false);
            progressBar.setProgress(percent);
            progressDetail.setText(percent + "%  |  " + done + "/" + total
                + " dosya  |  " + written + " yeni, " + existing
                + " korundu  |  " + (bytes / 1024) + " KB" + "\n" + fileLabel);
        });
    }

    private void updateFolder() {
        if (folderLabel != null) folderLabel.setText(gameTree == null
            ? "Oyun dizini secilmedi.\nLutfen xash klasorunu veya cstrike klasorunu sec."
            : "Oyun dizini: " + gameTree);
    }

    private void setWorking(boolean working) {
        runOnUiThread(() -> {
            addonsButton.setEnabled(!working);
            botButton.setEnabled(!working);
            compilerButton.setEnabled(!working);
            launchButton.setEnabled(!working);
            safeLaunchButton.setEnabled(!working);
        });
    }

    private void pickGame(int action) {
        nextAction = action;
        Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION
                | Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                | Intent.FLAG_GRANT_PERSISTABLE_URI_PERMISSION);
        startActivityForResult(picker, PICK_GAME);
    }

    private void ensureGameThen(int action) {
        if (gameTree == null) {
            pickGame(action);
        } else {
            perform(action);
        }
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) return;
        Uri uri = data.getData();

        if (request == PICK_GAME) {
            try {
                getContentResolver().takePersistableUriPermission(uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION | Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
                new ViexaArchive(this, uri); // validate cstrike before remembering
                gameTree = uri;
                getSharedPreferences("viexa_cs", MODE_PRIVATE)
                    .edit().putString("game_tree", uri.toString()).apply();
                updateFolder();
                setStatus("cstrike klasoru bulundu. Kuruluma hazir.");
                int action = nextAction;
                nextAction = NO_ACTION;
                if (action != NO_ACTION) perform(action);
            } catch (Exception e) {
                setStatus("Klasor secimi basarisiz: " + e.getMessage());
            }
        } else if (request == PICK_SMA) {
            Uri selected = uri;
            runTask("SMA derleniyor...", () -> {
                ViexaArchive game = new ViexaArchive(this, gameTree);
                return new ViexaSmaCompiler(this).compile(selected, game);
            });
        }
    }

    private interface Job { String run() throws Exception; }

    private void runTask(String heading, Job work) {
        setStatus(heading);
        setWorking(true);
        runOnUiThread(() -> {
            progressBar.setVisibility(View.VISIBLE);
            progressBar.setProgress(0);
            progressBar.setIndeterminate(true);
            progressDetail.setText("Islem hazirlaniyor / ZIP dogrulaniyor...");
        });
        worker.execute(() -> {
            String outcome;
            boolean success;
            try {
                outcome = work.run();
                success = true;
            } catch (Throwable e) {
                outcome = "ISLEM BASARISIZ:\n" + e.getMessage();
                success = false;
            }
            setStatus(outcome);
            final boolean doneOK = success;
            runOnUiThread(() -> {
                progressBar.setIndeterminate(false);
                if (doneOK) progressBar.setProgress(100);
                if (!doneOK) progressDetail.setText("ISLEM HATASI  |  Ayrintilar asagida.");
                else progressDetail.setText("ISLEM TAMAMLANDI  |  %100");
            });
            setWorking(false);
        });
    }

    private void perform(int action) {
        if (action == COMPILE) {
            Intent picker = new Intent(Intent.ACTION_OPEN_DOCUMENT);
            picker.setType("*/*");
            picker.addCategory(Intent.CATEGORY_OPENABLE);
            picker.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            startActivityForResult(picker, PICK_SMA);
            return;
        }
        boolean bots = action == INSTALL_BOTS;
        runTask(bots ? "E-Bot ve YaPB dosyalari yukleniyor..." : "Tum AMXX addons dosyalari kuruluyor...", () -> {
            ViexaArchive game = new ViexaArchive(this, gameTree);
            if (!game.isBundled())
                throw new IOException("Bu APK'da viexa-addons.zip yok. Tam Viexa paketini yukle.");
            ViexaArchive.Report result = game.install(bots, this::updateProgress);
            return (bots ? "BOT PAKETI KURULDU\n" : "ADDONS KURULDU\n")
                + result + "\nKonum: cstrike/addons\n"
                + "Mevcut duzenlenmis dosyalarin uzerine yazilmadi.";
        });
    }

    private void launchGame(boolean safeMode) {
        if (gameTree == null) {
            showSection(0);
            setStatus("Launch: once xash veya cstrike klasorunu sec.");
            return;
        }

        // 'meta list' = 0 plugins while 'meta version' works means Metamod
        // loaded, but it has not loaded AMXX. The older installer never
        // updated an existing, empty/wrong metamod/plugins.ini. Checking
        // that plugins.ini merely exists is not enough.
        if (!safeMode) {
            runTask("Metamod-R / AMXX 1.9 baglantisi denetleniyor...", () -> {
                ViexaArchive game = new ViexaArchive(this, gameTree);
                String installed = "";
                if (!game.hasCoreInstall()) {
                    if (!game.isBundled())
                        throw new IOException("Bu APK'da tam addons paketi bulunamadi.");
                    ViexaArchive.Report report = game.install(false, this::updateProgress);
                    if (!game.hasCoreInstall())
                        throw new IOException("Metamod-R ve AMXX kurulumu eksik kaldi.");
                    installed = report + "\\n";
                }

                // Always repair the plugin entry, including when the entire
                // addons folder was already present before this app was
                // installed. Back up the original ini, then replace ONLY
                // the AMXX entry with the absolute native ARM64 library path.
                String repair = game.ensureArm64AmxxPlugin(
                    getApplicationInfo().nativeLibraryDir);
                runOnUiThread(() -> launchVerifiedGame(false));
                return "Metamod-R / AMXX baglantisi hazir.\\n"
                    + installed + repair + "\\nOyun baslatiliyor.";
            });
            return;
        }
        launchVerifiedGame(true);
    }

    private void launchVerifiedGame(boolean safeMode) {
        try {
            getPackageManager().getPackageInfo(ENGINE, 0);
            String libs = getApplicationInfo().nativeLibraryDir;
            if (!new java.io.File(libs, "libcs_android_arm64.so").isFile()) {
                setStatus("CS16Client ARM64 oyun kutuphanesi APK'da bulunamadi.");
                return;
            }
            Intent gateway = new Intent()
                .setComponent(new ComponentName(ENGINE, "su.xash.engine.ViexaLaunchGateway"))
                .putExtra("viexa_tree_uri", gameTree.toString())
                .putExtra("gamelibdir", libs)
                .putExtra("package", getPackageName())
                .putExtra("viexa_safe_mode", safeMode);
            setStatus(safeMode
                ? "Guvenli Launch: AMXX kapali, oyunu test etmek icin motor aciliyor..."
                : "Launch: motor oyun dosyalarini ve dosya iznini kontrol ediyor...");
            startActivity(gateway);
        } catch (PackageManager.NameNotFoundException e) {
            new AlertDialog.Builder(this).setTitle("Viexa Xash3D gerekli")
                .setMessage("Viexa Xash3D FWGS uygulamasi yüklü degil. "
                    + "metaX gerekli degil; Viexa motor APK'sini kur.")
                .setPositiveButton("Tamam", null).show();
        } catch (Exception e) {
            setStatus("Launch basarisiz: " + e.getMessage()
                + "\nMotor ile CS16Client APK'larinin ayni yeni Viexa surumu olmasi gerekir.");
        }
    }

    private void openEngine() {
        try {
            Intent engineUI = new Intent().setComponent(
                new ComponentName(ENGINE, "su.xash.engine.MainActivity"));
            startActivity(engineUI);
            setStatus("Viexa Xash3D ayarlari acildi. Onceki cokme raporu burada gorunebilir.");
        } catch (Exception e) {
            setStatus("Motor ana ekrani acilamadi: " + e.getMessage());
        }
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}

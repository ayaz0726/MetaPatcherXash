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
        main.setPadding(dp(22), dp(28), dp(22), dp(24));
        scroll.addView(main);
        setContentView(scroll);

        TextView brand = text("VIEXA", 31, 0xFFFFCB69, true);
        brand.setLetterSpacing(0.11f);
        main.addView(brand);

        TextView sub = text("COUNTER-STRIKE 1.6  •  AMXX 1.9", 13, 0xFF9CA5B4, true);
        LinearLayout.LayoutParams subp = new LinearLayout.LayoutParams(-1, -2);
        subp.bottomMargin = dp(22);
        main.addView(sub, subp);

        folderLabel = text("", 13, 0xFFBEC8D8, false);
        folderLabel.setPadding(dp(15), dp(16), dp(15), dp(16));
        folderLabel.setBackground(shape(0xFF1C202A, 0xFF343B4A));
        LinearLayout.LayoutParams folderp = new LinearLayout.LayoutParams(-1, -2);
        folderp.bottomMargin = dp(12);
        main.addView(folderLabel, folderp);
        updateFolder();

        Button choose = button("Oyun Klasörünü Seç  •  xash / cstrike",
                0xFF282E3C, Color.WHITE, v -> pickGame(NO_ACTION));
        main.addView(choose);

        addonsButton = button("1   Addons'u Kur", 0xFFE0AA4A, 0xFF17191E,
                v -> ensureGameThen(INSTALL_ADDONS));
        main.addView(addonsButton);

        botButton = button("2   Bot Paketini Yükle  (E-Bot / YaPB)",
                0xFF282E3C, 0xFFFFDF9C, v -> ensureGameThen(INSTALL_BOTS));
        main.addView(botButton);

        compilerButton = button("3   SMA Compiler  (.sma → .amxx)",
                0xFF282E3C, Color.WHITE, v -> ensureGameThen(COMPILE));
        main.addView(compilerButton);

        launchButton = button("4   LAUNCH  •  Counter-Strike", 0xFF56B487,
                0xFF07140F, v -> launchGame());
        main.addView(launchButton);

        TextView hint = text(
            "Addons paketi APK icindedir. Ilk kurulumda yalnizca kendi xash "
            + "oyun klasorunu sec. SMA derleyici secilen dosyayi "
            + "addons/amxmodx/plugins icine kaydeder.", 12, 0xFF8F98A7, false);
        LinearLayout.LayoutParams hintp = new LinearLayout.LayoutParams(-1, -2);
        hintp.topMargin = dp(5);
        main.addView(hint, hintp);

        TextView statusTitle = text("KURULUM / DERLEME DURUMU", 13, 0xFFFFCB69, true);
        LinearLayout.LayoutParams labelp = new LinearLayout.LayoutParams(-1, -2);
        labelp.topMargin = dp(20);
        labelp.bottomMargin = dp(7);
        main.addView(statusTitle, labelp);

        status = text("Viexa hazir. Once oyun klasorunu sec.", 13, 0xFFE4EAF3, false);
        status.setTextIsSelectable(true);
        status.setPadding(dp(15), dp(16), dp(15), dp(16));
        status.setBackground(shape(0xFF1B202A, 0xFF373D4A));
        main.addView(status, new LinearLayout.LayoutParams(-1, -2));
        try {
            if (new ViexaArchive(this, gameTree).isBundled())
                setStatus("AMXX / Metamod-R addons.zip APK icinde hazir. Oyun klasorunu secip Addons'u Kur'a bas.");
        } catch (Exception ignored) {
            // First run intentionally has no saved tree.
        }
    }

    private void setStatus(String message) {
        if (status != null) runOnUiThread(() -> status.setText(message));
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
        worker.execute(() -> {
            String outcome;
            try { outcome = work.run(); }
            catch (Throwable e) { outcome = "ISLEM BASARISIZ:\n" + e.getMessage(); }
            setStatus(outcome);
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
            ViexaArchive.Report result = game.install(bots);
            return (bots ? "BOT PAKETI KURULDU\n" : "ADDONS KURULDU\n")
                + result + "\nKonum: cstrike/addons\n"
                + "Mevcut duzenlenmis dosyalarin uzerine yazilmadi.";
        });
    }

    private String rootPathFromTree() {
        try {
            String id = DocumentsContract.getTreeDocumentId(gameTree);
            if (id.startsWith("primary:")) {
                String relative = id.substring("primary:".length());
                if (relative.equalsIgnoreCase("cstrike")) relative = "";
                else if (relative.toLowerCase(java.util.Locale.ROOT).endsWith("/cstrike"))
                    relative = relative.substring(0, relative.length() - 8);
                return new java.io.File(Environment.getExternalStorageDirectory(), relative)
                    .getAbsolutePath();
            }
        } catch (Exception ignored) {}
        return null;
    }

    private void launchGame() {
        if (gameTree == null) {
            setStatus("Once xash/cstrike klasorunu sec.");
            return;
        }
        try {
            getPackageManager().getPackageInfo(ENGINE, 0);
            Intent game = new Intent()
                .setComponent(new ComponentName(ENGINE, "su.xash.engine.XashActivity"))
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP)
                .putExtra("gamedir", "cstrike")
                .putExtra("gamelibdir", getApplicationInfo().nativeLibraryDir)
                .putExtra("argv", "-dev 2 -console -log -dll @yapb")
                .putExtra("package", getPackageName());
            String path = rootPathFromTree();
            if (path != null) game.putExtra("basedir", path);
            startActivity(game);
        } catch (PackageManager.NameNotFoundException e) {
            new AlertDialog.Builder(this).setTitle("Viexa Xash3D gerekli")
                .setMessage("Viexa Xash3D FWGS APK'sini de kur. " +
                            "metaX veya baska bir oyun motoru gerekli degil.")
                .setPositiveButton("Tamam", null).show();
        } catch (Exception e) {
            setStatus("CS baslatilamadi: " + e.getMessage());
        }
    }

    @Override protected void onDestroy() {
        worker.shutdown();
        super.onDestroy();
    }
}

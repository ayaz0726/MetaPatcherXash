package su.xash.engine;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.ProgressDialog;
import android.content.Intent;
import android.content.Context;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.provider.Settings;
import android.util.Log;

import java.io.File;

/**
 * Explicit cross-APK launch gate. The CS16Client's SAF tree grant is NOT
 * equivalent to an all-files grant for this separate Xash3D engine package.
 * Never launch SDL/native code without ensuring that this process can read
 * the selected game directory itself.
 */
public final class ViexaLaunchGateway extends Activity {
    private static final String TAG = "ViexaLaunch";
    private static final int ACCESS_REQUEST = 4095;
    private String selectedTree;
    private String gameLibDir;
    private String clientPackage;
    private boolean safeMode;
    private boolean askedForAccess;
    private boolean bootstrapReady;
    private boolean bootstrapRunning;

    @Override public void onCreate(Bundle saved) {
        super.onCreate(saved);
        selectedTree = getIntent().getStringExtra("viexa_tree_uri");
        gameLibDir = getIntent().getStringExtra("gamelibdir");
        clientPackage = getIntent().getStringExtra("package");
        safeMode = getIntent().getBooleanExtra("viexa_safe_mode", false);
        if (saved != null) {
            askedForAccess = saved.getBoolean("askedForAccess", false);
            selectedTree = saved.getString("tree", selectedTree);
            gameLibDir = saved.getString("lib", gameLibDir);
            clientPackage = saved.getString("client", clientPackage);
            safeMode = saved.getBoolean("safe", safeMode);
            bootstrapReady = saved.getBoolean("bootstrapReady", false);
        }
        attemptLaunch();
    }

    @Override protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        out.putBoolean("askedForAccess", askedForAccess);
        out.putString("tree", selectedTree);
        out.putString("lib", gameLibDir);
        out.putString("client", clientPackage);
        out.putBoolean("safe", safeMode);
        out.putBoolean("bootstrapReady", bootstrapReady);
    }

    private void message(String title, String details, boolean offerSettings) {
        AlertDialog.Builder builder = new AlertDialog.Builder(this)
            .setTitle(title).setMessage(details)
            .setNegativeButton("Geri", (d, w) -> finish())
            .setOnCancelListener(d -> finish());
        if (offerSettings) {
            builder.setPositiveButton("Viexa Xash3D ayarlari", (d, w) -> {
                startActivity(new Intent(this, MainActivity.class));
                finish();
            });
        }
        builder.show();
    }

    private void askForStorageAccess() {
        askedForAccess = true;
        new AlertDialog.Builder(this)
            .setTitle("Viexa Xash3D dosya izni")
            .setMessage("CS16Client'in klasor izni Xash3D oyun motoruna aktarilmaz. "
                + "Oyunun cstrike / valve dosyalarini okuyabilmesi icin Viexa Xash3D FWGS "
                + "uygulamasina 'Tum dosyalara erisim' izni ver. Bu adim olmadan "
                + "Launch oyunu kapatabilir.")
            .setPositiveButton("Izni ac", (d, w) -> {
                try {
                    Intent settings = new Intent(Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION);
                    settings.setData(Uri.parse("package:" + getPackageName()));
                    startActivityForResult(settings, ACCESS_REQUEST);
                } catch (Exception e) {
                    try {
                        startActivityForResult(
                            new Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION),
                            ACCESS_REQUEST);
                    } catch (Exception error) {
                        message("Ayarlar acilamadi",
                            "Android ayarlarindan Viexa Xash3D icin Tum dosyalara erisim iznini ac.", true);
                    }
                }
            })
            .setNegativeButton("Simdi degil", (d, w) -> finish())
            .setOnCancelListener(d -> finish())
            .show();
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (request != ACCESS_REQUEST) return;
        attemptLaunch();
    }

    private void attemptLaunch() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R
            && !Environment.isExternalStorageManager()) {
            if (!askedForAccess) askForStorageAccess();
            else message("Dosya izni verilmedi",
                "Viexa Xash3D icin Tum dosyalara erisim kapali. "
                + "Oyunu acmak icin izni etkinlestirip tekrar Launch'a bas.", true);
            return;
        }
        if (selectedTree == null || !selectedTree.startsWith("content://")) {
            message("Oyun dizini bulunamadi",
                "CS16Client'e donup Oyun Klasorunu Sec bolumunden xash klasorunu sec.", false);
            return;
        }
        try {
            Uri tree = Uri.parse(selectedTree);
            final String id = android.provider.DocumentsContract.getTreeDocumentId(tree);
            if (id.indexOf(':') < 1 || id.contains(".."))
                throw new IllegalArgumentException("Gecersiz klasor yolu.");
            // Use the very same Xash3D path resolution as its own settings.
            su.xash.engine.util.GameDataDirectory.Result result =
                su.xash.engine.util.GameDataDirectory.INSTANCE.resolve(this, tree);
            if (!(result instanceof su.xash.engine.util.GameDataDirectory.Result.Success)) {
                throw new IllegalArgumentException(
                    "Motor bu klasore erisemiyor. Xash3D'nin dosya iznini ve oyun klasorunu kontrol et.");
            }
            File selected = ((su.xash.engine.util.GameDataDirectory.Result.Success)result).getDirectory();
            File gameRoot = selected;
            if (selected.getName().equalsIgnoreCase("cstrike"))
                gameRoot = selected.getParentFile();
            if (gameRoot == null || !gameRoot.isDirectory())
                throw new IllegalArgumentException("xash oyun kok klasoru bulunamadi.");
            File cstrike = new File(gameRoot, "cstrike");
            File valve = new File(gameRoot, "valve");
            if (!cstrike.isDirectory() || !valve.isDirectory())
                throw new IllegalArgumentException("Secilen klasorde hem cstrike/ hem valve/ olmali.");
            boolean gameInfo = new File(cstrike,"gameinfo.txt").isFile()
                || new File(cstrike,"liblist.gam").isFile();
            if (!gameInfo)
                throw new IllegalArgumentException("cstrike icinde gameinfo.txt / liblist.gam yok.");
            if (gameLibDir == null || !new File(gameLibDir).isDirectory()) {
                throw new IllegalArgumentException("Viexa CS16Client motor kutuphanesi yolu bulunamadi.");
            }
            String[] serverLibs = {"libcs_android_arm64.so", "libcs_android_armv7.so",
                "libyapb_android_arm64.so"};
            boolean foundLib = false;
            for (String lib : serverLibs) {
                if (new File(gameLibDir, lib).isFile()) { foundLib = true; break; }
            }
            if (!foundLib)
                throw new IllegalArgumentException("CS oyun sunucu kutuphanesi eksik, CS16Client'i yeniden kur.");
            if (!safeMode && !new File(gameLibDir, "libcs_android_arm64.so").isFile())
                throw new IllegalArgumentException(
                    "Viexa AMXX/ZP icin gerçek CS ARM64 sunucu DLL'i gerekli.");

            getSharedPreferences("app_preferences", Context.MODE_PRIVATE)
                .edit().putString("game_path", gameRoot.getAbsolutePath()).apply();

            if (!safeMode && !bootstrapReady) {
                // AMXX is staged into THIS engine package's private directory,
                // not just cstrike in the separate CS16Client's SAF domain.
                if (bootstrapRunning) return;
                bootstrapRunning = true;
                final ProgressDialog dialog = new ProgressDialog(this);
                dialog.setTitle("Metamod-R / AMXX 1.9 hazirlaniyor");
                dialog.setMessage("ARM64 kutuphaneleri kontrol ediliyor...");
                dialog.setIndeterminate(true);
                dialog.setCancelable(false);
                dialog.show();
                new Thread(() -> {
                    try {
                        String resultMessage = new ViexaAmxxBootstrap(this)
                            .prepare((count, file) -> runOnUiThread(() -> {
                                if (dialog.isShowing())
                                    dialog.setMessage(count + " dosya... " + file);
                            }));
                        Log.i(TAG, resultMessage);
                        runOnUiThread(() -> {
                            dialog.dismiss();
                            bootstrapRunning = false;
                            bootstrapReady = true;
                            attemptLaunch();
                        });
                    } catch (Exception e) {
                        Log.e(TAG, "Viexa ARM64 addons staging failed", e);
                        runOnUiThread(() -> {
                            dialog.dismiss();
                            bootstrapRunning = false;
                            message("Metamod-R / AMXX yuklenemedi",
                                "Motorun kendi addons paketi acilamadi:\n"
                                + e.getMessage() + "\n\nOyun modsuz acilmadi. "
                                + "Bu hatayi bana gonder.", false);
                        });
                    }
                }, "Viexa-AMXX-Bootstrap").start();
                return;
            }

            Intent game = new Intent(this, XashActivity.class);
            game.putExtra("gamedir", "cstrike");
            game.putExtra("basedir", gameRoot.getAbsolutePath());
            game.putExtra("gamelibdir", gameLibDir);
            game.putExtra("package", clientPackage);
            // 2026-12-07 crash-log-driven GameDLL correction:
            // AMXX Hamsandwich RegisterHam("player"/"weapon_p228") ultimately
            // calls Metamod MUTIL_CallGameEntity, which dlsym()s the GameDLL.
            // The *standalone* YaPB proxy does NOT export player/weapon_p228;
            // real CS DLL does. Previously -dll @yapb resulted in
            //   HamSandwich "Failed to retrieve classtype"
            //   ZP plugin_init native error, then HudSyncObject -1.
            //
            // Normal mode: Metamod-R -> actual CS GameDLL. Bot libraries
            // remain Metamod plugins through addons/metamod/plugins.ini,
            // including the native libyapb.so plugin already bundled.
            // Safe mode: retain historical standalone YaPB startup.
            final String gameArgs = safeMode
                ? "-dev 2 -console -log -dll @yapb"
                : "-dev 2 -console -log -dll @cs";
            game.putExtra("argv", gameArgs);
            Log.i(TAG, "Viexa GameDLL chain: " + (safeMode
                ? "YaPB standalone (no Metamod)"
                : "Metamod-R -> CS GameDLL; YaPB as Metamod plugin"));
            if (safeMode) {
                game.putExtra("env", new String[]{"XASH3D_DISABLE_AMXX", "1"});
            } else {
                game.putExtra("env", new String[]{"XASH3D_AMXX_LIBDIR",
                    new ViexaAmxxBootstrap(this).root().getAbsolutePath()});
            }
            Log.i(TAG, "Launch: gameRoot=" + gameRoot + ", safe=" + safeMode);
            startActivity(game);
            finish();
        } catch (Exception e) {
            Log.e(TAG, "Game launch preflight failed", e);
            message("Viexa Launch engellendi",
                e.getMessage() + "\n\nOyun kapatilmadi; eksik dosya/izin kontrol edildi. "
                + "AMXX'siz test icin CS16Client'taki Guvenli Baslat'i kullan.", true);
        }
    }
}

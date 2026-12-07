package su.xash.engine;

import android.content.Context;
import android.util.Log;

import java.io.BufferedInputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Bootstrap the exact bundled user-provided Android ARM64 AMXX/Metamod-R
 * libraries before Xash3D loads the Counter-Strike game server.
 *
 * The old launcher only installed cstrike/addons through the CS16Client SAF
 * UI. Xash3D in a separate Android process often had no loadable private
 * copy and silently ran the game without Metamod. This stage runs in the
 * engine process itself and uses the engine's own assets/viexa-addons.zip.
 *
 * Never modifies the user's cstrike tree, metaX installation, or settings.
 */
public final class ViexaAmxxBootstrap {
    public interface Progress {
        void update(int files, String currentFile);
    }

    private static final String TAG = "ViexaAMXXBootstrap";
    private static final String ASSET = "viexa-addons.zip";
    private static final String SHA256 =
        "c630751cbf8982a31e72485ef74d77554118a871ff90d5dfa33836a2f535f1c7";
    private static final String MARKER = ".viexa-arm64-ready-v3";
    private static final int MAX_ENTRIES = 4000;
    private static final long MAX_BYTES = 256L * 1024 * 1024;

    private final Context ctx;

    public ViexaAmxxBootstrap(Context ctx) {
        this.ctx = ctx;
    }

    public File root() {
        return new File(ctx.getFilesDir(), "viexa-amxx-staged");
    }

    private static void checkRelative(String value) throws IOException {
        if (value.isEmpty() || value.startsWith("/") || value.indexOf('\\') >= 0
            || value.indexOf('\u0000') >= 0 || value.length() > 512) {
            throw new IOException("Guvenli olmayan ZIP yolu");
        }
        for (String element : value.split("/", -1)) {
            if (element.isEmpty() || element.equals(".") || element.equals("..")) {
                throw new IOException("Guvenli olmayan ZIP yolu: " + value);
            }
        }
    }

    private static void copy(InputStream in, OutputStream out, long max) throws IOException {
        byte[] buffer = new byte[32768];
        long copied = 0L;
        int n;
        while ((n = in.read(buffer)) != -1) {
            copied += n;
            if (copied > max) throw new IOException("Dosya boyut siniri asildi.");
            out.write(buffer, 0, n);
        }
    }

    private void checkAssetHash() throws IOException {
        try {
            MessageDigest sha = MessageDigest.getInstance("SHA-256");
            try (InputStream input = ctx.getAssets().open(ASSET)) {
                byte[] bytes = new byte[32768];
                int n;
                while ((n = input.read(bytes)) != -1) sha.update(bytes, 0, n);
            }
            byte[] digest = sha.digest();
            StringBuilder out = new StringBuilder();
            for (byte b : digest) out.append(String.format(Locale.US, "%02x", b & 255));
            if (!SHA256.equals(out.toString())) {
                throw new IOException("Viexa addons.zip imza/ozet uyusmazligi.");
            }
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IOException("SHA256 kullanilamiyor", e);
        }
    }

    private static boolean isArm64Library(String name) {
        return name.endsWith(".so")
            && (name.contains("_arm64.so") ||
                !name.contains("_armv7") && !name.contains("_amd64")
                    && !name.contains("_x86.so"));
    }

    private static String stagedPath(String source) {
        String suffix = "_arm64.so";
        if (source.startsWith("addons/amxmodx/") && source.endsWith(suffix)) {
            return source.substring(0, source.length() - suffix.length()) + ".so";
        }
        return source;
    }

    private boolean hasEssentials(File target) {
        return new File(target, MARKER).isFile()
            && new File(target, "addons/metamod/dlls/libmetamod_android_arm64.so").length() > 200000
            && new File(target, "addons/amxmodx/dlls/libmm_amxmodx.so").length() > 200000
            && new File(target, "addons/amxmodx/modules/libamxx_fakemeta.so").length() > 20000
            && new File(target, "addons/metamod/plugins.ini").length() > 50;
    }

    public String prepare(Progress progress) throws IOException {
        if (!android.os.Build.SUPPORTED_ABIS[0].equals("arm64-v8a")) {
            throw new IOException("Bu AMXX paketi sadece Android ARM64 icin hazirlandi.");
        }
        File dest = root().getCanonicalFile();
        if (hasEssentials(dest)) {
            Log.i(TAG, "ARM64 Metamod/AMXX private libraries already staged: " + dest);
            return "Metamod-R ve AMXX ARM64 kutuphaneleri hazir.";
        }
        checkAssetHash();
        if (!dest.mkdirs() && !dest.isDirectory()) {
            throw new IOException("Motorun AMXX dizini olusturulamadi: " + dest);
        }
        int seen = 0;
        long bytes = 0;
        try (ZipInputStream zip = new ZipInputStream(
                new BufferedInputStream(ctx.getAssets().open(ASSET)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String original = entry.getName();
                if (!original.startsWith("addons/"))
                    throw new IOException("Beklenmeyen addons.zip ogesi: " + original);
                String trimmed = original.endsWith("/")
                    ? original.substring(0, original.length() - 1) : original;
                if (trimmed.equals("addons")) {
                    zip.closeEntry();
                    continue;
                }
                checkRelative(trimmed);
                if (++seen > MAX_ENTRIES)
                    throw new IOException("Addons ZIP dosya sayisi siniri");
                if (!entry.isDirectory() && trimmed.endsWith(".so")
                    && !isArm64Library(trimmed)) {
                    zip.closeEntry();
                    continue;
                }
                String rel = stagedPath(trimmed);
                File out = new File(dest, rel).getCanonicalFile();
                if (!out.getPath().startsWith(dest.getPath() + File.separator))
                    throw new IOException("ZIP dizin ihlali: " + rel);
                if (entry.isDirectory()) {
                    if (!out.mkdirs() && !out.isDirectory()) {
                        throw new IOException("Addons alt dizini olusmadi: " + rel);
                    }
                } else {
                    File parent = out.getParentFile();
                    if (!parent.mkdirs() && !parent.isDirectory())
                        throw new IOException("Addons dizini olusmadi: " + rel);
                    File tmp = new File(parent, out.getName() + ".tmp");
                    try {
                        try (FileOutputStream stream = new FileOutputStream(tmp)) {
                            byte[] buf = new byte[32768];
                            int n;
                            while ((n = zip.read(buf)) != -1) {
                                bytes += n;
                                if (bytes > MAX_BYTES)
                                    throw new IOException("AMXX toplam dosya boyutu siniri");
                                stream.write(buf, 0, n);
                            }
                            stream.getFD().sync();
                        }
                        if (out.exists() && !out.delete())
                            throw new IOException("Eski AMXX dosyasi degistirilemedi: " + rel);
                        if (!tmp.renameTo(out))
                            throw new IOException("AMXX kutuphanesi konumuna tasinamadi: " + rel);
                        if (out.getName().endsWith(".so") && !out.setExecutable(true, true))
                            Log.w(TAG, "Could not set executable bit on " + rel);
                    } finally {
                        if (tmp.exists()) tmp.delete();
                    }
                    if (progress != null && seen % 10 == 0)
                        progress.update(seen, rel);
                }
                zip.closeEntry();
            }
        }
        File marker = new File(dest, MARKER);
        try (FileOutputStream done = new FileOutputStream(marker)) {
            done.write(("Viexa ARM64 AMXX staged: " + seen + " entries, " + bytes + " bytes\n").getBytes("UTF-8"));
        }
        if (!hasEssentials(dest)) {
            marker.delete();
            throw new IOException("Metamod-R/AMXX cekirdek kutuphaneleri hazirlanamadi.");
        }
        Log.i(TAG, "Metamod-R / AMXX ARM64 staged: " + dest + ", entries=" + seen);
        return "AMXX ARM64 motor dosyalari hazirlandi: " + seen + " oge.";
    }
}

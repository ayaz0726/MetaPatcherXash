package su.xash.cs16client;

import android.content.ContentResolver;
import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;

import java.io.BufferedInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.HashMap;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Non-destructive SAF installer for the complete user-supplied addons.zip.
 * Builds from public source do not carry the private reference ZIP; an
 * individually signed Viexa package can embed assets/viexa-addons.zip.
 */
public final class ViexaArchive {
    public static final String ASSET = "viexa-addons.zip";
    public static final String EXPECTED_SHA256 =
        "c630751cbf8982a31e72485ef74d77554118a871ff90d5dfa33836a2f535f1c7";
    private static final int MAX_FILES = 3000;
    private static final long MAX_BYTES = 256L * 1024 * 1024;

    private final Context context;
    private final ContentResolver cr;
    private final Uri tree;
    private final Uri cstrike;
    private final Map<String, Uri> directoryCache = new HashMap<>();

    public ViexaArchive(Context context, Uri tree) throws IOException {
        this.context = context;
        this.cr = context.getContentResolver();
        this.tree = tree;
        final String rootId = DocumentsContract.getTreeDocumentId(tree);
        final Uri root = DocumentsContract.buildDocumentUriUsingTree(tree, rootId);
        if ("cstrike".equalsIgnoreCase(nameOf(root))) cstrike = root;
        else cstrike = findChild(root, "cstrike");
        if (cstrike == null || !DocumentsContract.Document.MIME_TYPE_DIR.equals(typeOf(cstrike)))
            throw new IOException("cstrike klasoru bulunamadi. xash veya cstrike klasorunu sec.");
        directoryCache.put("", cstrike);
    }

    public boolean isBundled() {
        try (InputStream ignored = context.getAssets().open(ASSET)) { return true; }
        catch (IOException e) { return false; }
    }

    public Uri cstrike() { return cstrike; }

    /**
     * Confirm that the game folder contains the ACTUAL bootstrap config and
     * Metamod/AMXX server modules. A ZIP asset alone does not install anything.
     * Used before Launch to avoid silently running a vanilla server.
     */
    public boolean hasCoreInstall() throws IOException {
        Uri addons = findChild(cstrike, "addons");
        if (addons == null) return false;
        Uri mm = findChild(addons, "metamod");
        Uri amxx = findChild(addons, "amxmodx");
        if (mm == null || amxx == null) return false;
        Uri mmDll = findChild(mm, "dlls");
        Uri amxxDll = findChild(amxx, "dlls");
        Uri configs = findChild(amxx, "configs");
        if (mmDll == null || amxxDll == null || configs == null) return false;
        return findChild(mmDll, "libmetamod_android_arm64.so") != null
            && findChild(amxxDll, "libmm_amxmodx_arm64.so") != null
            && findChild(mm, "plugins.ini") != null
            && findChild(configs, "plugins.ini") != null;
    }


    /**
     * Ensure Metamod loads the ACTUAL installed AMXX ARM64 library.
     * The old addons.zip installer preserved any existing plugins.ini and
     * Metamod therefore often had no working AMXX entry. The new bridge
     * avoids Android external-storage dlopen restrictions by using the
     * extracted native library in the CS16Client APK. It backs up config.
     */
    public String ensureArm64AmxxPlugin(String nativeLibraryDir) throws IOException {
        java.io.File core = new java.io.File(nativeLibraryDir, "libmm_amxmodx.so");
        if (!core.isFile() || core.length() < 200_000)
            throw new IOException("AMXX ARM64 libmm_amxmodx.so APK native klasorunde yok.");
        String full = core.getCanonicalPath();
        if (!full.startsWith("/data/") || full.contains(" ")
                || !full.endsWith("/libmm_amxmodx.so"))
            throw new IOException("AMXX ARM64 kutuphane yolu gecersiz.");
        Uri parent = ensureDir("addons/metamod");
        Uri file = findChild(parent, "plugins.ini");
        if (file == null)
            file = DocumentsContract.createDocument(cr, parent,
                "application/octet-stream", "plugins.ini");
        if (file == null) throw new IOException("Metamod plugins.ini olusturulamadi.");
        byte[] original;
        try (InputStream in = cr.openInputStream(file)) {
            if (in == null) throw new IOException("Metamod plugins.ini okunamadi.");
            java.io.ByteArrayOutputStream bytes = new java.io.ByteArrayOutputStream();
            copy(in, bytes, 128 * 1024);
            original = bytes.toByteArray();
        }
        String previous = new String(original, StandardCharsets.UTF_8);
        String desired = "linux " + full;
        StringBuilder fixed = new StringBuilder();
        boolean written = false;
        for (String row : previous.split("\\r?\\n", -1)) {
            String trimmed = row.trim().toLowerCase(java.util.Locale.US);
            boolean amxxLine = !trimmed.startsWith(";") && !trimmed.startsWith("#")
                && !trimmed.startsWith("//") && trimmed.contains("libmm_amxmodx")
                && (trimmed.startsWith("linux ") || trimmed.startsWith("lin64 ")
                    || trimmed.startsWith("lin32 "));
            if (amxxLine) {
                if (!written) {
                    fixed.append(desired).append('\n');
                    written = true;
                }
            } else fixed.append(row).append('\n');
        }
        if (!written) fixed.append(desired).append('\n');
        String updated = fixed.toString().replaceAll("\\n+$", "\\n");
        if (updated.equals(previous) || updated.equals(previous + "\n"))
            return "AMXX Metamod yolu hazir: " + full;

        // Preserve the user's original configuration before updating AMXX.
        Uri backup = findChild(parent, "plugins.ini.viexa-backup");
        if (backup == null) {
            backup = DocumentsContract.createDocument(cr, parent,
                "application/octet-stream", "plugins.ini.viexa-backup");
            if (backup == null) throw new IOException("Metamod plugins.ini yedegi olusturulamadi.");
            try (OutputStream output = cr.openOutputStream(backup, "wt")) {
                if (output == null) throw new IOException("Metamod plugins.ini yedegi yazilamadi.");
                output.write(original);
            }
        }
        try (OutputStream output = cr.openOutputStream(file, "wt")) {
            if (output == null) throw new IOException("Metamod plugins.ini guncellenemedi.");
            output.write(updated.getBytes(StandardCharsets.UTF_8));
        }
        return "AMXX ARM64 Metamod girisi etkinlestirildi: " + full;
    }

    private String column(Uri uri, String column) throws IOException {
        try (Cursor cursor = cr.query(uri, new String[]{column}, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) return cursor.getString(0);
        } catch (Exception e) { throw new IOException("Klasore erisilemiyor: " + e.getMessage(), e); }
        return null;
    }

    public String nameOf(Uri uri) throws IOException {
        return column(uri, DocumentsContract.Document.COLUMN_DISPLAY_NAME);
    }

    private String typeOf(Uri uri) throws IOException {
        return column(uri, DocumentsContract.Document.COLUMN_MIME_TYPE);
    }

    private Uri findChild(Uri parent, String name) throws IOException {
        Uri children = DocumentsContract.buildChildDocumentsUriUsingTree(
            tree, DocumentsContract.getDocumentId(parent));
        try (Cursor cursor = cr.query(children,
            new String[]{DocumentsContract.Document.COLUMN_DOCUMENT_ID,
                         DocumentsContract.Document.COLUMN_DISPLAY_NAME}, null, null, null)) {
            if (cursor != null) {
                while (cursor.moveToNext()) {
                    if (name.equals(cursor.getString(1)))
                        return DocumentsContract.buildDocumentUriUsingTree(tree, cursor.getString(0));
                }
            }
        } catch (Exception e) { throw new IOException("Klasor okunamadi: " + e.getMessage(), e); }
        return null;
    }

    public Uri ensureDir(String relative) throws IOException {
        if (relative.isEmpty()) return cstrike;
        Uri cached = directoryCache.get(relative);
        if (cached != null) return cached;
        validateRelative(relative);
        int slash = relative.lastIndexOf('/');
        String parentPath = slash < 0 ? "" : relative.substring(0, slash);
        String folderName = slash < 0 ? relative : relative.substring(slash + 1);
        Uri parent = ensureDir(parentPath);
        Uri folder = findChild(parent, folderName);
        if (folder == null) {
            try {
                folder = DocumentsContract.createDocument(cr, parent,
                    DocumentsContract.Document.MIME_TYPE_DIR, folderName);
            } catch (Exception e) { throw new IOException("Klasor olusturulamadi: " + relative, e); }
        }
        if (folder == null || !DocumentsContract.Document.MIME_TYPE_DIR.equals(typeOf(folder)))
            throw new IOException("Dosya bir klasorle cakisti: " + relative);
        directoryCache.put(relative, folder);
        return folder;
    }

    private static void validateRelative(String relative) throws IOException {
        if (relative.length() > 512 || relative.startsWith("/") || relative.contains("\\")
            || relative.indexOf('\0') >= 0)
            throw new IOException("Guvenli olmayan ZIP yolu");
        for (String part : relative.split("/", -1)) {
            if (part.isEmpty() || ".".equals(part) || "..".equals(part))
                throw new IOException("Guvenli olmayan ZIP klasoru: " + relative);
        }
    }

    public Uri writePlugin(String outputName, InputStream source) throws IOException {
        if (!outputName.matches("[A-Za-z0-9_+.-]{1,100}\\.amxx") || outputName.startsWith("."))
            throw new IOException("Gecersiz AMXX dosya adi");
        Uri parent = ensureDir("addons/amxmodx/plugins");
        Uri file = findChild(parent, outputName);
        if (file == null) {
            file = DocumentsContract.createDocument(cr, parent,
                "application/octet-stream", outputName);
        }
        if (file == null) throw new IOException("Eklenti dosyasi yazilamadi.");
        try (OutputStream out = cr.openOutputStream(file, "wt")) {
            if (out == null) throw new IOException("Dosyaya yazilamadi.");
            copy(source, out, MAX_BYTES);
        }
        return file;
    }

    public static final class Report {
        public int written;
        public int existing;
        public long bytes;
        public String toString() {
            return written + " dosya kuruldu, " + existing + " mevcut dosya korundu. "
                + bytes / 1024 + " KB yazildi.";
        }
    }

    public interface ProgressListener {
        void onProgress(int scanned, int total, String file, int installed, int kept, long bytes);
    }

    private int countInstallable(boolean botsOnly) throws IOException {
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(
                new BufferedInputStream(context.getAssets().open(ASSET)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (!entry.isDirectory() && name.startsWith("addons/")) {
                    boolean bot = name.startsWith("addons/ebot/")
                        || name.startsWith("addons/yapb/");
                    if (!botsOnly || bot) count++;
                }
                zip.closeEntry();
            }
        }
        return count;
    }

    public Report install(boolean botsOnly) throws IOException {
        return install(botsOnly, null);
    }

    public Report install(boolean botsOnly, ProgressListener listener) throws IOException {
        String actualHash = digest();
        if (!EXPECTED_SHA256.equalsIgnoreCase(actualHash))
            throw new IOException("Paket dogrulanamadi (addons.zip SHA-256).");
        int totalFiles = countInstallable(botsOnly);
        if (totalFiles == 0) throw new IOException("Paket bos, kurulacak dosya yok.");
        if (listener != null) listener.onProgress(0, totalFiles, "Paket dogrulandi", 0, 0, 0);
        Report report = new Report();
        int seen = 0;
        long totalBytes = 0;
        try (ZipInputStream zip = new ZipInputStream(
            new BufferedInputStream(context.getAssets().open(ASSET)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String entryName = entry.getName();
                if (!entryName.startsWith("addons/"))
                    throw new IOException("ZIP icinde beklenmeyen dosya var");
                String rel = entryName.endsWith("/") ? entryName.substring(0, entryName.length()-1) : entryName;
                if (rel.equals("addons")) { zip.closeEntry(); continue; }
                validateRelative(rel);
                boolean bot = rel.startsWith("addons/ebot/") || rel.startsWith("addons/yapb/");
                if (botsOnly && !bot) { zip.closeEntry(); continue; }
                if (entry.isDirectory()) {
                    ensureDir(rel);
                } else {
                    if (++seen > MAX_FILES) throw new IOException("ZIP dosya sayisi sinirini asti.");
                    int sep = rel.lastIndexOf('/');
                    Uri parent = ensureDir(rel.substring(0, sep));
                    String fileName = rel.substring(sep + 1);
                    Uri existing = findChild(parent, fileName);
                    if (existing != null) {
                        // Never overwrite a customized plugins.ini / ZP setup.
                        report.existing++;
                    } else {
                        Uri created = DocumentsContract.createDocument(cr, parent,
                            "application/octet-stream", fileName);
                        if (created == null) throw new IOException("Dosya olusturulamadi: " + rel);
                        try {
                            try (OutputStream out = cr.openOutputStream(created, "w")) {
                                if (out == null) throw new IOException("Dosya yazilamadi: " + rel);
                                byte[] buf = new byte[32768];
                                int n;
                                while ((n = zip.read(buf)) != -1) {
                                    totalBytes += n;
                                    if (totalBytes > MAX_BYTES) throw new IOException("ZIP boyut siniri.");
                                    out.write(buf, 0, n);
                                    report.bytes += n;
                                }
                            }
                            report.written++;
                        } catch (Exception writeError) {
                            // Never leave a broken, half-written file that a retry
                            // would mistake for an installed addon.
                            try { DocumentsContract.deleteDocument(cr, created); }
                            catch (Exception ignored) {}
                            if (writeError instanceof IOException) throw (IOException) writeError;
                            throw new IOException("Dosya kurulamadi: " + rel, writeError);
                        }
                    }
                }
                if (!entry.isDirectory() && (!botsOnly || bot) && listener != null) {
                    listener.onProgress(seen, totalFiles, rel, report.written,
                        report.existing, report.bytes);
                }
                zip.closeEntry();
            }
        } catch (SecurityException e) {
            throw new IOException("Oyun klasorune yazma izni yok.", e);
        }
        if (report.written == 0 && report.existing == 0)
            throw new IOException("ZIP'te kurulacak dosya bulunamadi.");
        return report;
    }

    private String digest() throws IOException {
        try (InputStream in = context.getAssets().open(ASSET)) {
            MessageDigest d = MessageDigest.getInstance("SHA-256");
            byte[] buf = new byte[32768];
            int n;
            while ((n = in.read(buf)) != -1) d.update(buf, 0, n);
            StringBuilder hex = new StringBuilder(64);
            for (byte b : d.digest()) hex.append(String.format("%02x", b & 0xff));
            return hex.toString();
        } catch (java.security.NoSuchAlgorithmException e) { throw new IOException(e); }
    }

    public static long copy(InputStream input, OutputStream output, long max) throws IOException {
        byte[] buf = new byte[32768];
        long total = 0;
        int n;
        while ((n = input.read(buf)) != -1) {
            total += n;
            if (total > max) throw new IOException("Dosya fazla buyuk.");
            output.write(buf, 0, n);
        }
        return total;
    }
}

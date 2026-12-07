package su.xash.cs16client;

import android.content.Context;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import java.io.BufferedInputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Real Android ARM64 AMXX 1.9 SMA -> AMXX compiler.
 * Uses the PIE executable libamxxpc.so (not a stub or System.loadLibrary).
 * The executable is packaged in the private signed build's jniLibs/arm64-v8a.
 */
public final class ViexaSmaCompiler {
    private static final long MAX_SMA = 4L * 1024 * 1024;

    private final Context ctx;
    public ViexaSmaCompiler(Context ctx) { this.ctx = ctx; }

    private String fileName(Uri document) throws IOException {
        try (Cursor c = ctx.getContentResolver().query(document,
                new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null)) {
            if (c != null && c.moveToFirst()) return c.getString(0);
        }
        throw new IOException("SMA dosya adi okunamadi.");
    }

    private static String safeSmaName(String name) throws IOException {
        if (name == null || !name.matches("[A-Za-z0-9_+.-]{1,100}\\.sma")
                || name.startsWith(".")) throw new IOException("Lutfen bir .sma dosyasi sec.");
        return name;
    }

    private File prepareIncludes(File workspace) throws IOException {
        File includes = new File(workspace, "include");
        if (!includes.mkdirs() && !includes.isDirectory())
            throw new IOException("Compiler include klasoru olusturulamadi");
        final String prefix = "addons/amxmodx/scripting/include/";
        int count = 0;
        try (ZipInputStream zip = new ZipInputStream(
                new BufferedInputStream(ctx.getAssets().open(ViexaArchive.ASSET)))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                String name = entry.getName();
                if (!name.startsWith(prefix)) {
                    zip.closeEntry();
                    continue;
                }
                String relative = name.substring(prefix.length());
                if (relative.isEmpty() || relative.indexOf('\\') >= 0 || relative.startsWith("/")
                        || relative.indexOf('\0') >= 0) {
                    zip.closeEntry();
                    continue;
                }
                for (String part : relative.split("/")) {
                    if (".".equals(part) || "..".equals(part) || part.isEmpty())
                        throw new IOException("Guvenli olmayan include yolu.");
                }
                File out = new File(includes, relative).getCanonicalFile();
                if (!out.getPath().startsWith(includes.getCanonicalPath() + File.separator))
                    throw new IOException("Gecersiz include yolu");
                if (entry.isDirectory()) {
                    out.mkdirs();
                } else {
                    if (!out.getParentFile().mkdirs() && !out.getParentFile().isDirectory())
                        throw new IOException("Include klasoru olusmadi");
                    try (FileOutputStream fout = new FileOutputStream(out)) {
                        ViexaArchive.copy(zip, fout, 2L * 1024 * 1024);
                    }
                    count++;
                }
                zip.closeEntry();
            }
        }
        if (count < 10)
            throw new IOException("SMA derleyici include dosyalari bulunamadi.");
        return includes;
    }

    public String compile(Uri smaUri, ViexaArchive game) throws IOException {
        String name = safeSmaName(fileName(smaUri));
        File executable = new File(ctx.getApplicationInfo().nativeLibraryDir, "libamxxpc.so");
        if (!executable.isFile())
            throw new IOException("ARM64 SMA compiler eksik. libamxxpc.so APK icinde olmali.");
        File workspace = new File(ctx.getCacheDir(), "viexa-compiler");
        if (!workspace.mkdirs() && !workspace.isDirectory())
            throw new IOException("Derleme klasoru hazirlanamadi.");
        File includes = prepareIncludes(workspace);
        File source = new File(workspace, name);
        File output = new File(workspace, name.substring(0, name.length()-4) + ".amxx");
        output.delete();

        try (InputStream in = ctx.getContentResolver().openInputStream(smaUri);
             FileOutputStream fout = new FileOutputStream(source)) {
            if (in == null) throw new IOException("SMA dosyasi acilamadi.");
            ViexaArchive.copy(in, fout, MAX_SMA);
        }
        List<String> args = new ArrayList<>();
        args.add(executable.getAbsolutePath());
        args.add("-i" + includes.getAbsolutePath());
        args.add("-o" + output.getAbsolutePath());
        args.add(source.getAbsolutePath());
        ProcessBuilder builder = new ProcessBuilder(args).directory(workspace);
        builder.redirectErrorStream(true);
        builder.environment().put("LD_LIBRARY_PATH", ctx.getApplicationInfo().nativeLibraryDir);
        StringBuilder messages = new StringBuilder();
        int exit;
        try {
            Process proc = builder.start();
            try (BufferedReader reader = new BufferedReader(
                    new InputStreamReader(proc.getInputStream(), StandardCharsets.UTF_8))) {
                String line;
                while ((line = reader.readLine()) != null) {
                    if (messages.length() < 12000) messages.append(line).append('\n');
                }
            }
            exit = proc.waitFor();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("Derleme iptal edildi.", e);
        }

        if (exit != 0 || !output.isFile() || output.length() < 256) {
            output.delete();
            throw new IOException("SMA derlemesi basarisiz (kod " + exit + ").\n"
                    + messages.toString());
        }
        try (FileInputStream in = new FileInputStream(output)) {
            game.writePlugin(output.getName(), in);
        }
        return "Basarili: cstrike/addons/amxmodx/plugins/" + output.getName()
                + "\nBoyut: " + output.length() + " bayt.\n\n" + messages.toString()
                + "\nNOT: Oyun eklentisini yuklemek icin plugins.ini icine eklemek gerekebilir.";
    }
}

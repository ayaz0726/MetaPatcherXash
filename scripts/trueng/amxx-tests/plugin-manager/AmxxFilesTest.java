import su.xash.engine.model.AmxxFiles;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.*;
import java.util.zip.*;

public final class AmxxFilesTest {
    private static int checks;
    private static void check(boolean value, String name) { if (!value) throw new AssertionError(name); ++checks; }
    private interface Operation { void run() throws Exception; }
    private static void rejects(Operation operation, String name) throws Exception {
        try { operation.run(); } catch (IOException expected) { ++checks; return; }
        throw new AssertionError(name);
    }
    private static byte[] zip(Map<String, byte[]> files) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(output)) {
            for (Map.Entry<String, byte[]> item : files.entrySet()) {
                zip.putNextEntry(new ZipEntry(item.getKey())); zip.write(item.getValue()); zip.closeEntry();
            }
        }
        return output.toByteArray();
    }
    private static String read(File file) throws IOException { return new String(AmxxFiles.read(file, 2 * 1024 * 1024), StandardCharsets.UTF_8); }
    private static void text(File file, String text) throws IOException { AmxxFiles.write(file, text.getBytes(StandardCharsets.UTF_8)); }
    public static void main(String[] args) throws Exception {
        File plugin = new File(args[0]), fixture = new File(args[1]);
        byte[] pluginBytes = AmxxFiles.read(plugin, AmxxFiles.MAX_PLUGIN_BYTES);
        check(AmxxFiles.inspectPlugin(plugin).natives.contains("register_plugin"), "real5488 native table");
        check(AmxxFiles.inspectPlugin(fixture).libraries.contains("nvault"), "modern required-library tag");
        check(AmxxFiles.inspectPlugin(new File(args[2])).natives.contains("register_concmd"), "stock plugin with debug data larger than runtime memory");
        File workspace = Files.createTempDirectory("trueng-installer-test-").toFile();
        try {
            File app = new File(workspace, "amxx"), game = new File(workspace, "cstrike");
            AmxxFiles.mkdir(app); AmxxFiles.mkdir(game);
            AmxxFiles.StagedPackage standalone = AmxxFiles.stage(new ByteArrayInputStream(pluginBytes), "hello.amxx", new File(workspace, "single"));
            check(standalone.items.size() == 1 && standalone.plugins.contains("hello.amxx"), "standalone plugin staging");
            Map<String, byte[]> files = new LinkedHashMap<>();
            files.put("Example/cstrike/addons/amxmodx/plugins/hello.amxx", pluginBytes);
            files.put("Example/cstrike/addons/amxmodx/configs/custom.cfg", "mode 1\n".getBytes(StandardCharsets.UTF_8));
            files.put("Example/cstrike/models/player/custom/custom.mdl", new byte[]{1,2,3});
            files.put("Example/cstrike/addons/amxmodx/modules/fun_amxx_i386.so", new byte[]{4,5});
            AmxxFiles.StagedPackage bundle = AmxxFiles.stage(new ByteArrayInputStream(zip(files)), "mod.zip", new File(workspace, "bundle"));
            check(bundle.items.size() == 3 && bundle.gameFiles, "wrapped standard addon/game paths");
            check(bundle.warnings.size() == 1, "desktop module not installed");
            AmxxFiles.install(bundle.items, app, game, new File(workspace, "install"));
            check(new File(app, "plugins/hello.amxx").isFile(), "plugin installed into actual AMXX root");
            check(Arrays.equals(AmxxFiles.read(new File(game, "models/player/custom/custom.mdl"), 10), new byte[]{1,2,3}), "game resource installed");
            check(!new File(app, "modules/fun_amxx_i386.so").exists(), "desktop SO excluded");
            AmxxFiles.StagedPackage mixedCase = AmxxFiles.stage(new ByteArrayInputStream(zip(Collections.singletonMap("Bundle/Addons/AMXModX/Plugins/hello.amxx", pluginBytes))), "case.zip", new File(workspace, "mixed-case"));
            check(mixedCase.plugins.contains("hello.amxx") && mixedCase.items.get(0).path.equals("plugins/hello.amxx"), "Windows AMXX folder case normalized before validation");
            check(!AmxxFiles.recover(app, new File(workspace, "install")), "successful transaction not rolled back");

            File main = new File(app, "configs/plugins.ini"), mapList = new File(app, "configs/maps/plugins-de_dust2.ini");
            text(main, "; custom comment\nhello.amxx debug\nother.amxx\n");
            text(mapList, "hello.amxx\n");
            AmxxFiles.setEnabled(app, "hello.amxx", false);
            check(read(main).contains("; hello.amxx debug") && read(mapList).contains("; hello.amxx"), "disable all load lists");
            AmxxFiles.setEnabled(app, "hello.amxx", true);
            check(read(main).equals("; custom comment\nhello.amxx debug\nother.amxx\n"), "toggle preserves comments/order/debug/newlines");
            AmxxFiles.setEnabled(app, "new.amxx", true);
            check(AmxxFiles.pluginLines(read(main)).stream().anyMatch(p -> p.fileName.equals("new.amxx") && p.enabled), "enable adds a new plugin once");
            text(main, "hello.amxx disabled ; blocked by package\n");
            check(!AmxxFiles.pluginLine(read(main).trim()).enabled && AmxxFiles.pluginLine(read(main).trim()).blocked, "official disabled directive is inactive");
            AmxxFiles.setEnabled(app, "hello.amxx", true);
            check(read(main).equals("hello.amxx ; blocked by package\n"), "enable removes blocking directive and preserves inline comment");

            File original = new File(app, "configs/rollback.cfg"), replacement = new File(workspace, "replacement");
            text(original, "old-value"); text(replacement, "new-value");
            AmxxFiles.mkdir(new File(game, "models/cannot-overwrite-directory"));
            List<AmxxFiles.Item> broken = Arrays.asList(new AmxxFiles.Item("amxx", "configs/rollback.cfg", replacement), new AmxxFiles.Item("game", "models/cannot-overwrite-directory", replacement));
            rejects(() -> AmxxFiles.install(broken, app, game, new File(workspace, "failed")), "late write failure");
            check(read(original).equals("old-value"), "failed package restores overwritten file");
            File recovery = new File(workspace, "interrupted");
            text(new File(recovery, "before/0"), "before-interruption"); text(original, "half-installed");
            Properties journal = new Properties(); journal.setProperty("gameRoot", game.getCanonicalPath()); journal.setProperty("committed", "false"); journal.setProperty("count", "1"); journal.setProperty("0.scope", "amxx"); journal.setProperty("0.path", "configs/rollback.cfg"); journal.setProperty("0.existed", "true");
            AmxxFiles.saveProperties(new File(recovery, "journal.properties"), journal);
            check(AmxxFiles.recover(app, recovery) && read(original).equals("before-interruption"), "interrupted install recovered on restart");

            Map<String, byte[]> escape = Collections.singletonMap("../outside.txt", new byte[]{1});
            rejects(() -> AmxxFiles.stage(new ByteArrayInputStream(zip(escape)), "bad.zip", new File(workspace, "escape")), "parent path rejected");
            check(!new File(workspace, "outside.txt").exists(), "nothing written outside staging");
            rejects(() -> AmxxFiles.inside(app, "/absolute"), "absolute destination rejected");
            rejects(() -> AmxxFiles.inside(app, "configs/../../escape"), "parent destination rejected");
            rejects(() -> AmxxFiles.inside(app, ".trueng-assets.properties"), "installer state cannot be imported");
            File wrongCell = new File(workspace, "wrong-cell.amxx"); byte[] changed = pluginBytes.clone(); changed[7] = 8; AmxxFiles.write(wrongCell, changed);
            rejects(() -> AmxxFiles.inspectPlugin(wrongCell), "64-bit Pawn image rejected");
            File damaged = new File(workspace, "damaged.amxx"); changed = pluginBytes.clone(); changed[8] = (byte)0xff; changed[9] = (byte)0xff; changed[10] = (byte)0xff; changed[11] = 0x7f; AmxxFiles.write(damaged, changed);
            rejects(() -> AmxxFiles.inspectPlugin(damaged), "invalid compressed extent rejected");
            Map<String, byte[]> duplicates = new LinkedHashMap<>(); duplicates.put("plugins/hello.amxx", pluginBytes); duplicates.put("addons/amxmodx/plugins/hello.amxx", pluginBytes);
            rejects(() -> AmxxFiles.stage(new ByteArrayInputStream(zip(duplicates)), "duplicate.zip", new File(workspace, "duplicate")), "duplicate mapped destination rejected");
            System.out.println("AMXX installer tests PASS: " + checks + " checks using real5488 bytecode");
        } finally {
            try (java.util.stream.Stream<java.nio.file.Path> paths = Files.walk(workspace.toPath())) {
                paths.sorted(Comparator.reverseOrder()).forEach(path -> { try { Files.delete(path); } catch (IOException error) { throw new UncheckedIOException(error); } });
            }
        }
    }
}

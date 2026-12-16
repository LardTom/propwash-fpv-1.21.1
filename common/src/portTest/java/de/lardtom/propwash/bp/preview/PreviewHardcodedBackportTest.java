package de.lardtom.propwash.bp.preview;

import de.lardtom.propwash.preview.PreviewBuild;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.net.URISyntaxException;
import java.net.URL;
import java.net.URLClassLoader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PreviewHardcodedBackportTest {
    private static final String EXPECTED_PROPERTY = "propwash.preview.expected";
    private static final String SWITCH = "de.lardtom.propwash.preview.PreviewSwitch";
    private static final String BUILD = "de.lardtom.propwash.preview.PreviewBuild";
    private static final String SWITCH_INTERNAL = "de/lardtom/propwash/preview/PreviewSwitch";
    private static final String BUILD_INTERNAL = "de/lardtom/propwash/preview/PreviewBuild";
    private static final List<String> PACKAGES = List.of("de/lardtom/propwash/preview/", "de/lardtom/propwash/bp/preview/");
    private static final String MIXINS = "de/lardtom/propwash/mixin/preview/";
    private static final String MARK = "de/lardtom/propwash/preview/client/PreviewMark";
    private static final String SHADERS = "de/lardtom/propwash/bp/preview/PreviewShaders";
    private static final String MARK_MIXIN = "de/lardtom/propwash/mixin/preview/client/GameRendererMixin";
    private static final String TITLE_MIXIN = "de/lardtom/propwash/mixin/core/client/MinecraftMixin";
    private static final List<Hook> HOOKS = List.of(
            new Hook(MARK_MIXIN, "propwash$previewMark", MARK + ".draw"),
            new Hook(TITLE_MIXIN, "propwash$previewTitle", BUILD_INTERNAL + "#TITLE"));
    private static final List<String> MARK_ENTRY_POINTS = List.of("draw");
    private static final String SWITCH_SOURCE = "src/upstream/java/de/lardtom/propwash/preview/PreviewSwitch.java";
    private static final List<String> FLAG_TOKENS = List.of("propwash-build", "Propwash-Preview", "propwash_preview", "PROPWASH_PREVIEW");
    private static final List<String> FORBIDDEN_TYPES = List.of(
            "java/util/Properties", "java/util/jar/", "java/util/zip/", "java/util/prefs/", "java/nio/file/", "java/io/File", "java/net/",
            "java/lang/Package", "java/lang/ProcessEnvironment",
            "net/minecraft/client/Options", "net/minecraft/client/OptionInstance", "net/minecraft/client/KeyMapping",
            "net/minecraft/client/gui/Font", "net/minecraft/client/gui/font/", "net/minecraft/network/chat/", "net/minecraft/locale/",
            "net/minecraft/client/resources/", "net/minecraft/resources/", "net/minecraft/client/renderer/texture/",
            "net/minecraft/server/packs/", "net/minecraft/commands/", "com/mojang/brigadier/",
            "de/lardtom/propwash/config/", "de/lardtom/propwash/platform/", "de/lardtom/propwash/input/", "de/lardtom/propwash/server/",
            "de/lardtom/propwash/ui/");
    private static final Map<String, List<String>> SHADER_SOURCE_TYPES = Map.of(SHADERS, List.of("net/minecraft/resources/ResourceLocation",
            "net/minecraft/server/packs/resources/Resource", "net/minecraft/server/packs/resources/ResourceProvider"));
    private static final Map<String, List<String>> FORBIDDEN_MEMBERS = Map.of(
            "java/lang/System", List.of("getProperty", "getProperties", "getenv"),
            "java/lang/Boolean", List.of("getBoolean"),
            "java/lang/Integer", List.of("getInteger"),
            "java/lang/Long", List.of("getLong"),
            "java/lang/Class", List.of("getResource", "getResourceAsStream"),
            "java/lang/ClassLoader", List.of("getResource", "getResourceAsStream", "getResources", "getSystemResource",
                    "getSystemResourceAsStream", "getSystemResources"),
            "java/lang/Module", List.of("getResourceAsStream"));
    private static final List<String> VANILLA_GUI_TYPES = List.of("net/minecraft/client/gui/GuiGraphics", "net/minecraft/client/renderer/RenderType",
            "net/minecraft/client/renderer/RenderStateShard", "net/minecraft/client/renderer/GameRenderer", "net/minecraft/client/renderer/MultiBufferSource",
            "net/minecraft/server/packs/resources/ResourceManager");
    private static Map<String, ClassFiles.Model> mainClasses;

    private static boolean expected() {
        return Boolean.parseBoolean(System.getProperty(EXPECTED_PROPERTY, "false"));
    }

    private static Path commonDir() {
        String resources = System.getProperty("propwash.testResources");
        assertNotNull(resources, "propwash.testResources fehlt (Test-Task in common/build.gradle)");
        return Path.of(resources).getParent().getParent().getParent();
    }

    private static Path classesRoot() {
        try {
            return Path.of(PreviewBuild.class.getProtectionDomain().getCodeSource().getLocation().toURI());
        } catch (URISyntaxException e) {
            throw new IllegalStateException(e);
        }
    }

    private static synchronized Map<String, ClassFiles.Model> mainClasses() {
        if (mainClasses != null) {
            return mainClasses;
        }
        Path root = classesRoot();
        assertTrue(Files.isDirectory(root), "Klassen von common liegen nicht in einem Verzeichnis: " + root);
        Map<String, ClassFiles.Model> found = new LinkedHashMap<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(path -> path.toString().endsWith(".class")).sorted().toList()) {
                String name = root.relativize(file).toString().replace('\\', '/');
                name = name.substring(0, name.length() - ".class".length());
                if (name.endsWith("package-info") || name.endsWith("module-info")) {
                    continue;
                }
                found.put(name, ClassFiles.parse(Files.readAllBytes(file)));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        assertTrue(found.containsKey(BUILD_INTERNAL), "PreviewBuild nicht unter " + root);
        assertTrue(found.containsKey(MARK_MIXIN), "GameRendererMixin nicht unter " + root);
        mainClasses = found;
        return found;
    }

    private static ClassFiles.Model mainClass(String internalName) {
        ClassFiles.Model model = mainClasses().get(internalName);
        assertNotNull(model, "Klasse fehlt: " + internalName);
        return model;
    }

    private static boolean inPreviewPackages(String internalName) {
        return PACKAGES.stream().anyMatch(internalName::startsWith);
    }

    private static boolean watermarkCode(String internalName) {
        return inPreviewPackages(internalName) || internalName.startsWith(MIXINS);
    }

    private static String outer(String internalName) {
        int nested = internalName.indexOf('$');
        return nested < 0 ? internalName : internalName.substring(0, nested);
    }

    @Test
    void switchIsACompileTimeConstantInItsOwnClass() throws ReflectiveOperationException {
        Class<?> type = Class.forName(SWITCH);
        Field enabled = type.getField("ENABLED");
        Field version = type.getField("VERSION");
        for (Field field : List.of(enabled, version)) {
            int modifiers = field.getModifiers();
            assertTrue(Modifier.isPublic(modifiers) && Modifier.isStatic(modifiers) && Modifier.isFinal(modifiers), field + " nicht public static final");
        }
        assertEquals(boolean.class, enabled.getType());
        assertEquals(String.class, version.getType());
        ClassFiles.Model model = mainClass(SWITCH_INTERNAL);
        assertEquals(2, model.fields().size(), "PreviewSwitch soll nur ENABLED und VERSION enthalten");
        for (ClassFiles.Member field : model.fields()) {
            assertTrue(field.constant(), field.name() + " ist keine Konstante im Klassencode (ConstantValue fehlt)");
        }
        assertTrue(model.methods().stream().allMatch(method -> method.name().equals("<init>")), "PreviewSwitch darf keine Methoden haben");
    }

    @Test
    void noClassReadsTheSwitchAtRuntime() {
        for (Map.Entry<String, ClassFiles.Model> entry : mainClasses().entrySet()) {
            if (entry.getKey().equals(SWITCH_INTERNAL)) {
                continue;
            }
            for (String[] ref : entry.getValue().pool().memberRefs()) {
                assertFalse(ref[0].equals(SWITCH_INTERNAL), entry.getKey() + " liest PreviewSwitch." + ref[1] + " zur Laufzeit statt als Konstante");
                assertFalse(ref[0].equals(BUILD_INTERNAL) && ref[1].equals("ENABLED"), entry.getKey() + " liest PreviewBuild.ENABLED zur Laufzeit");
            }
        }
        for (ClassFiles.Member field : mainClass(BUILD_INTERNAL).fields()) {
            if (field.isStatic()) {
                assertTrue(field.isFinal(), "PreviewBuild." + field.name() + " ist veränderlich");
            }
        }
        for (Method method : List.of(PreviewBuild.class.getDeclaredMethods())) {
            assertFalse(method.getName().equals("read") || method.getName().equals("fromClasspath"),
                    "PreviewBuild." + method.getName() + " liest ein Kennzeichen zur Laufzeit");
        }
    }

    @Test
    void noMainClassNamesAFlagFilePropertyOrVariable() {
        List<String> hits = new ArrayList<>();
        for (Map.Entry<String, ClassFiles.Model> entry : mainClasses().entrySet()) {
            for (String text : entry.getValue().pool().texts()) {
                for (String token : FLAG_TOKENS) {
                    if (text.contains(token)) {
                        hits.add(entry.getKey() + ": „" + text + "“");
                    }
                }
                if (text.startsWith("propwash.preview")) {
                    hits.add(entry.getKey() + ": „" + text + "“");
                }
            }
        }
        assertTrue(hits.isEmpty(), "Hauptcode nennt Kennzeichen, Systemeigenschaft oder Umgebungsvariable des Vorschau-Schalters: " + hits);
    }

    @Test
    void watermarkCodeHasNoRuntimeSource() {
        List<String> hits = new ArrayList<>();
        for (Map.Entry<String, ClassFiles.Model> entry : mainClasses().entrySet()) {
            if (!watermarkCode(entry.getKey())) {
                continue;
            }
            List<String> allowed = SHADER_SOURCE_TYPES.getOrDefault(outer(entry.getKey()), List.of());
            for (String name : entry.getValue().pool().classes()) {
                if (allowed.contains(name)) {
                    continue;
                }
                for (String forbidden : FORBIDDEN_TYPES) {
                    if (name.startsWith(forbidden) || name.startsWith("[L" + forbidden)) {
                        hits.add(entry.getKey() + " → " + name);
                    }
                }
            }
            for (String[] ref : entry.getValue().pool().memberRefs()) {
                List<String> members = FORBIDDEN_MEMBERS.get(ref[0]);
                if (members != null && members.contains(ref[1])) {
                    hits.add(entry.getKey() + " → " + ref[0] + "." + ref[1]);
                }
            }
            for (String text : entry.getValue().pool().texts()) {
                if (text.contains("GameRule")) {
                    hits.add(entry.getKey() + " → " + text);
                }
            }
        }
        assertTrue(hits.isEmpty(), "Wasserzeichen-Code fragt eine Laufzeitquelle ab (Datei, Systemeigenschaft, Umgebung, Einstellung, Taste, "
                + "Befehl, Spielregel, Sprachdatei, Schrift, Textur, Ressourcen oder Mod-Metadaten): " + hits);
    }

    @Test
    void flagFilesAndSystemPropertiesCannotFlipTheSwitch() throws Exception {
        boolean expected = expected();
        String opposite = Boolean.toString(!expected);
        Path fake = Files.createTempDirectory("propwash-preview-flag");
        Path metaInf = Files.createDirectories(fake.resolve("META-INF"));
        Files.writeString(metaInf.resolve("propwash-build.properties"), "preview=" + opposite + "\n", StandardCharsets.UTF_8);
        Files.writeString(metaInf.resolve("MANIFEST.MF"), "Manifest-Version: 1.0\nPropwash-Preview: " + opposite + "\n", StandardCharsets.UTF_8);
        List<String> keys = List.of("propwash.preview", "propwash_preview", "propwash.preview.enabled", "propwash.selftest.preview", "PROPWASH_PREVIEW");
        Properties saved = new Properties();
        for (String key : keys) {
            String value = System.getProperty(key);
            if (value != null) {
                saved.setProperty(key, value);
            }
            System.setProperty(key, opposite);
        }
        try (URLClassLoader loader = new URLClassLoader(new URL[]{fake.toUri().toURL(), classesRoot().toUri().toURL()},
                ClassLoader.getPlatformClassLoader())) {
            Class<?> build = Class.forName(BUILD, true, loader);
            assertTrue(build.getClassLoader() == loader, "PreviewBuild nicht frisch geladen");
            assertEquals(expected, build.getMethod("enabled").invoke(null),
                    "Kennzeichen-Datei, Manifest oder Systemeigenschaft mit " + opposite + " hat den Vorschau-Schalter umgestellt");
        } finally {
            for (String key : keys) {
                if (saved.containsKey(key)) {
                    System.setProperty(key, saved.getProperty(key));
                } else {
                    System.clearProperty(key);
                }
            }
            try (Stream<Path> files = Files.walk(fake)) {
                for (Path path : files.sorted((a, b) -> b.getNameCount() - a.getNameCount()).toList()) {
                    Files.deleteIfExists(path);
                }
            }
        }
    }

    @Test
    void releaseBuildLeavesTheWatermarkPathInactive() {
        boolean enabled = expected();
        ClassFiles.Model mark = mainClass(MARK);
        if (enabled) {
            for (Hook hook : HOOKS) {
                ClassFiles.Model owner = mainClass(hook.owner());
                List<String> handler = ClassFiles.calls(owner, owner.method(hook.handler()));
                assertTrue(handler.contains(hook.call()), "Vorschau-Build: " + hook.owner() + "." + hook.handler() + " ruft " + hook.call()
                        + " nicht auf: " + handler);
            }
            for (String name : MARK_ENTRY_POINTS) {
                assertFalse(ClassFiles.calls(mark, mark.method(name)).isEmpty(), "Vorschau-Build: PreviewMark." + name + " tut nichts");
            }
            return;
        }
        for (Hook hook : HOOKS) {
            ClassFiles.Model owner = mainClass(hook.owner());
            List<String> handler = ClassFiles.calls(owner, owner.method(hook.handler()));
            assertTrue(handler.isEmpty(), "Release-Build: " + hook.owner() + "." + hook.handler() + " ruft noch etwas auf: " + handler);
        }
        for (String name : MARK_ENTRY_POINTS) {
            List<String> body = ClassFiles.calls(mark, mark.method(name));
            assertTrue(body.isEmpty(), "Release-Build: PreviewMark." + name + " enthält noch Code: " + body);
        }
        List<String> callers = new ArrayList<>();
        for (Map.Entry<String, ClassFiles.Model> entry : mainClasses().entrySet()) {
            if (inPreviewPackages(entry.getKey())) {
                continue;
            }
            for (String name : entry.getValue().pool().classes()) {
                if (inPreviewPackages(name) && !name.equals(BUILD_INTERNAL)) {
                    callers.add(entry.getKey() + " → " + name);
                }
            }
        }
        assertTrue(callers.isEmpty(), "Release-Build: Klassen außerhalb von preview verweisen noch auf das Wasserzeichen: " + callers);
    }

    @Test
    void watermarkIsDrawnOnlyWithItsOwnShader() {
        List<String> hits = new ArrayList<>();
        for (Map.Entry<String, ClassFiles.Model> entry : mainClasses().entrySet()) {
            if (!inPreviewPackages(entry.getKey())) {
                continue;
            }
            for (String name : entry.getValue().pool().classes()) {
                if (VANILLA_GUI_TYPES.contains(name)) {
                    hits.add(entry.getKey() + " → " + name);
                }
            }
            for (String[] ref : entry.getValue().pool().memberRefs()) {
                if (VANILLA_GUI_TYPES.contains(ref[0])) {
                    hits.add(entry.getKey() + " → " + ref[0] + "." + ref[1]);
                }
            }
        }
        assertTrue(hits.isEmpty(), "Wasserzeichen-Code zeichnet über die Vanilla-GUI oder greift auf Shader aus den Ressourcen zu: " + hits);
        ClassFiles.Model shaders = mainClass(SHADERS);
        List<String> refs = shaders.pool().memberRefs().stream().map(ref -> ref[0] + "." + ref[1] + ref[2]).toList();
        assertTrue(refs.contains("net/minecraft/client/renderer/ShaderInstance.<init>(Lnet/minecraft/server/packs/resources/ResourceProvider;"
                + "Ljava/lang/String;Lcom/mojang/blaze3d/vertex/VertexFormat;)V"), "PreviewShaders übersetzt nicht mit eigener Quelle: " + refs);
        assertTrue(refs.contains("com/mojang/blaze3d/vertex/BufferUploader.drawWithShader(Lcom/mojang/blaze3d/vertex/MeshData;)V"),
                "PreviewShaders zeichnet nicht selbst: " + refs);
        List<String> drawCalls = ClassFiles.calls(shaders, shaders.method("drawMark"));
        assertTrue(drawCalls.contains(SHADERS + ".mark"), "drawMark nutzt nicht den eigenen Shader: " + drawCalls);
        if (expected()) {
            ClassFiles.Model mark = mainClass(MARK);
            assertTrue(ClassFiles.calls(mark, mark.method("draw")).contains(SHADERS + ".drawMark"), "PreviewMark zeichnet nicht über PreviewShaders");
        }
    }

    @Test
    void committedSwitchIsTheReleaseDefault() throws IOException {
        Path source = commonDir().resolve(SWITCH_SOURCE);
        assertTrue(Files.isRegularFile(source), "Vorgabe fehlt: " + source);
        String text = Files.readString(source, StandardCharsets.UTF_8);
        assertTrue(text.contains("    public static final boolean ENABLED = false;\n"), "Vorgabe ist nicht der Release (ENABLED = false): " + source);
        assertTrue(text.contains("    public static final String VERSION = \"\";\n"), "Vorgabe ohne leere VERSION: " + source);
    }

    @Test
    void switchMatchesTheBuild() throws ReflectiveOperationException, IOException {
        Class<?> type = Class.forName(SWITCH);
        boolean enabled = type.getField("ENABLED").getBoolean(null);
        String version = (String) type.getField("VERSION").get(null);
        assertEquals(expected(), enabled, "PreviewSwitch.ENABLED passt nicht zum Build-Schalter propwash_preview=" + expected());
        Properties gradle = new Properties();
        try (var in = Files.newBufferedReader(commonDir().getParent().resolve("gradle.properties"), StandardCharsets.UTF_8)) {
            gradle.load(in);
        }
        String projectVersion = gradle.getProperty("version", "").trim();
        if (enabled) {
            assertEquals(projectVersion, version, "Vorschau-Build mit fremder Versionsnummer");
        } else {
            assertTrue(version.isEmpty() || version.equals(projectVersion), "Release mit fremder Versionsnummer: " + version);
        }
    }

    private record Hook(String owner, String handler, String call) {
    }
}

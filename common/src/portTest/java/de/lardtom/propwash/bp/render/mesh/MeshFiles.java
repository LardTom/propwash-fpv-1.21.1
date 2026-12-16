package de.lardtom.propwash.bp.render.mesh;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

final class MeshFiles implements MeshModels.Source {
    static final Path RESOURCES = Path.of("src/upstream/resources");
    static final List<String> NAMESPACES = List.of("propwash", "justmoreparts", "camdrones", "mobdefense");

    @Override
    public JsonObject read(String id) {
        int colon = id.indexOf(':');
        String ns = id.substring(0, colon);
        String path = id.substring(colon + 1);
        if ("minecraft".equals(ns)) {
            try (InputStream in = MeshFiles.class.getResourceAsStream("/assets/minecraft/models/" + path + ".json")) {
                return in == null ? null : JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
        Path file = RESOURCES.resolve("assets/" + ns + "/mesh/" + path + ".json");
        if (!Files.isRegularFile(file)) {
            return null;
        }
        try {
            return JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static boolean textureExists(String sprite) {
        int colon = sprite.indexOf(':');
        String ns = sprite.substring(0, colon);
        String path = "assets/" + ns + "/textures/" + sprite.substring(colon + 1) + ".png";
        if ("minecraft".equals(ns)) {
            return MeshFiles.class.getResource("/" + path) != null;
        }
        return Files.isRegularFile(RESOURCES.resolve(path));
    }

    static List<String> ids(String ns) {
        Path root = RESOURCES.resolve("assets/" + ns + "/mesh");
        List<String> ids = new ArrayList<>();
        try (Stream<Path> files = Files.walk(root)) {
            files.filter(p -> p.toString().endsWith(".json")).sorted().forEach(p -> {
                String rel = root.relativize(p).toString().replace('\\', '/');
                ids.add(ns + ":" + rel.substring(0, rel.length() - 5));
            });
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return ids;
    }
}

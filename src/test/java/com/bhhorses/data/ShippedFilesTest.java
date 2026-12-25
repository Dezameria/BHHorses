package com.bhhorses.data;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Every file a horse or a piece of gear names has to be there; the game would only show it as something missing. */
class ShippedFilesTest {

    private static final Path RESOURCES = Path.of(System.getProperty("bhhorses.resources"));
    private static final Path ASSETS = RESOURCES.resolve("assets/bhhorses");

    private static JsonObject json(Path path) throws Exception {
        return JsonParser.parseString(Files.readString(path)).getAsJsonObject();
    }

    private static List<Path> list(String folder) throws Exception {
        try (Stream<Path> files = Files.list(RESOURCES.resolve(folder))) {
            return files.toList();
        }
    }

    private static String id(Path file) {
        return file.getFileName().toString().replace(".json", "");
    }

    @Test
    void nothingIsMissing() throws Exception {
        List<String> missing = new ArrayList<>();
        JsonObject english = json(ASSETS.resolve("lang/en_us.json"));
        JsonObject thai = json(ASSETS.resolve("lang/th_th.json"));
        assertEquals(english.keySet(), thai.keySet());
        for (String kind : List.of("horse", "gear")) {
            for (Path file : list("data/bhhorses/bhhorses/" + kind)) {
                JsonObject look = json(file).getAsJsonObject("look");
                List<JsonObject> parts = new ArrayList<>();
                look.getAsJsonArray("parts").forEach(part -> parts.add(part.getAsJsonObject()));
                for (JsonObject part : parts) {
                    need(missing, "bhhorses/models/" + path(part, "model") + ".geo.json");
                    need(missing, path(part, "texture"));
                }
                if (kind.equals("horse")) {
                    need(missing, "bhhorses/models/" + path(look, "body") + ".geo.json");
                    need(missing, "bhhorses/animations/" + path(look, "animations") + ".animation.json");
                    need(missing, path(look, "texture"));
                }
                need(missing, "models/item/" + kind + "/" + id(file) + ".json");
                need(missing, "textures/item/" + kind + "/" + id(file) + ".png");
                if (!english.has(kind + ".bhhorses." + id(file))) {
                    missing.add("a name for " + id(file));
                }
            }
        }
        assertEquals(List.of(), missing);
    }

    private static String path(JsonObject json, String key) {
        return json.get(key).getAsString().replace("bhhorses:", "");
    }

    private static void need(List<String> missing, String path) {
        if (!Files.exists(ASSETS.resolve(path))) {
            missing.add(path);
        }
    }
}

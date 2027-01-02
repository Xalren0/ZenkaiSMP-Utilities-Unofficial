package fr.zenkaismputilities.mixin;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.Test;

/** A mixin missing from its list does nothing, and nobody sees it: no error, no line in the log. */
public class MixinListTest {
    private static final Path SOURCES = Path.of(System.getProperty("sources"), "fr/zenkaismputilities");

    @Test
    public void everyMixinIsInItsList() throws Exception {
        check("mixin", "zenkaismp_utilities.mixins.json");
        check("compat", "zenkaismp_utilities.compat.mixins.json");
    }

    private static void check(String folder, String list) throws Exception {
        Path root = SOURCES.resolve(folder);
        Set<String> written = new TreeSet<>();
        try (Stream<Path> files = Files.walk(root)) {
            for (Path file : files.filter(f -> f.toString().endsWith(".java")).toList()) {
                if (!Files.readString(file).contains("\n@Mixin(")) continue;
                String name = root.relativize(file).toString().replace('\\', '.').replace('/', '.');
                written.add(name.substring(0, name.length() - ".java".length()));
            }
        }
        String json = Files.readString(SOURCES.resolve("../../../resources").resolve(list));
        Set<String> listed = new TreeSet<>();
        for (String key : new String[]{"client", "mixins"}) {
            int at = json.indexOf("\"" + key + "\"");
            if (at < 0) continue;
            Matcher name = Pattern.compile("\"([\\w.]+)\"").matcher(json.substring(json.indexOf('[', at), json.indexOf(']', at)));
            while (name.find()) listed.add(name.group(1));
        }
        assertTrue(list, listed.size() > 10);
        assertEquals(list, listed, written);
    }
}

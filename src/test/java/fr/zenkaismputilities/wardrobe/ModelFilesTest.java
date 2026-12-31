package fr.zenkaismputilities.wardrobe;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.junit.Test;

public class ModelFilesTest {
    /** One face without a valid place slows down the sort of every item on the screen, and is missing from the item. */
    @Test
    public void everyCornerHasAPlace() throws Exception {
        List<Path> files;
        try (Stream<Path> all = Files.walk(Path.of(ModelFilesTest.class.getResource("/assets/zenkaismp_utilities/finer_items.txt").toURI()).resolveSibling("models"))) {
            files = all.filter(path -> path.toString().endsWith(".obj")).collect(Collectors.toList());
        }
        assertTrue(files.size() > 50);
        for (Path file : files)
            for (String line : Files.readAllLines(file)) assertFalse(file + ": " + line, line.contains("NaN") || line.contains("Infinity"));
    }
}

package fr.zenkaismputilities.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

public class DiskTest {
    @Rule
    public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void whatIsWrittenIsReadAgain() {
        Path file = folder.getRoot().toPath().resolve("new folder/list.txt");
        Disk.write(file, "42");
        assertEquals(Integer.valueOf(42), Disk.read(file, Integer::valueOf));
        Disk.append(file, "0");
        assertEquals(Integer.valueOf(420), Disk.read(file, Integer::valueOf));
        Disk.delete(file);
        assertFalse(Files.exists(file));
        Disk.delete(file);
    }

    /** A copy of the folder of the game is enough to change computer, and an older install gets its copy. */
    @Test
    public void theMissingTwinIsMadeFromTheOther() throws Exception {
        Path home = folder.getRoot().toPath().resolve("home/chests.json"), copy = folder.getRoot().toPath().resolve("config/mod/chests.json");
        Disk.twin(home, copy);
        assertFalse(Files.exists(home) || Files.exists(copy));
        Disk.write(copy, "new computer");
        Disk.twin(home, copy);
        assertEquals("new computer", Files.readString(home));
        Files.delete(copy);
        Disk.twin(home, copy);
        assertEquals("new computer", Files.readString(copy));
        Disk.write(home, "newer");
        Disk.twin(home, copy);
        assertEquals("never over a file", "new computer", Files.readString(copy));
    }

    @Test
    public void aMissingFileIsNotAnError() throws Exception {
        assertNull(Disk.read(folder.getRoot().toPath().resolve("nothing.json"), text -> text));
        assertEquals(0, folder.getRoot().list().length);
    }

    @Test
    public void aDamagedFileKeepsACopy() throws Exception {
        Path file = folder.newFile("prices.json").toPath();
        Files.writeString(file, "{ cut by a pow");
        assertNull(Disk.read(file, Integer::valueOf));
        // The next save replaces the file: what the player may still repair is in the copy.
        Disk.write(file, "1");
        assertEquals("{ cut by a pow", Files.readString(file.resolveSibling("prices.json.bad")));
        assertTrue(Files.exists(file));
    }
}

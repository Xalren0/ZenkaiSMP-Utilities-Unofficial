package fr.zenkaismputilities.wardrobe;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

public class LayersTest {
    private static void hear(Layers.Memory memory, int parts, int ticks) {
        for (int i = 0; i < ticks; i++) memory.read(parts);
    }

    @Test
    public void aMessageDoesNotChangeTheLayers() {
        Layers.Memory memory = new Layers.Memory();
        hear(memory, 0x0F, 1);
        assertEquals("without the mod, the setting is the real one", 0x0E, memory.real());
        for (int code = 1; code < 31; code++) hear(memory, Skins.SPEAKS | 1 | code << 1, 6);
        assertEquals("codes of a message", 0x0E, memory.real());
        hear(memory, Skins.SPEAKS | 0x31, Layers.STILL + 1);
        assertEquals("a setting that stays still", 0x30, memory.real());
    }

    @Test
    public void allIsShownBeforeTheRealSettingIsKnown() {
        Layers.Memory memory = new Layers.Memory();
        hear(memory, Skins.SPEAKS | 8, 3);
        assertEquals(Skins.OUTFIT, memory.real());
    }
}

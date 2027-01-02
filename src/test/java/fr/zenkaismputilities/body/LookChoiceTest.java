package fr.zenkaismputilities.body;

import static org.junit.Assert.*;

import com.google.gson.Gson;
import fr.zenkaismputilities.form.FormBook;
import fr.zenkaismputilities.wardrobe.WardrobeSettings;
import java.util.Map;
import org.junit.Test;

public class LookChoiceTest {
    @Test
    public void presetThenFormThenBase() {
        Map<String, String> forms = Map.of("supersaiyan:supersaiyan2", "gold", "kaioken:x10", "red");
        assertEquals("base", LookChoice.of(null, forms, "", "", "base"));
        assertEquals("base", LookChoice.of(null, forms, "zenkaigod:ritual", "", "base"));
        assertEquals("gold", LookChoice.of(null, forms, "SuperSaiyan:supersaiyan2", "", "base"));
        assertEquals("red", LookChoice.of(null, forms, "supersaiyan:supersaiyan2", "kaioken:x10", "base"));
        assertEquals("mine", LookChoice.of("mine", forms, "supersaiyan:supersaiyan2", "", "base"));
    }

    /** Presets written before the 3.1: read as they were, and nothing to change in the look. */
    @Test
    public void oldPresetsChangeNothing() {
        var skins = new Gson().fromJson("{\"name\":\"Broly\",\"slots\":{\"cape\":\"midnight_cape\"}}", WardrobeSettings.SkinPreset.class);
        assertEquals("midnight_cape", skins.slots.get("cape"));
        assertNull(skins.body);
        var form = new Gson().fromJson("{\"name\":\"Blue\",\"skins\":\"Broly\",\"key\":\"\",\"ki\":100,\"form\":\"zenkaigod:ssjblue\"}", FormBook.Power.class);
        assertEquals("Blue", form.name);
        assertEquals("Broly", form.skins);
        assertNull(form.body);
        for (String bad : new String[]{null, "", "@@", "AAAA"}) assertNull(BodySettings.look(bad));
    }

    @Test
    public void aLookComesBackFromAPreset() {
        BodyLook look = new BodyLook();
        look.beard = 5;
        look.shoulders = 120;
        look.layers.add(new BodyLook.Layer(Motif.CLAWS));
        String text = BodySettings.text(look.bytes());
        assertTrue(text.length() <= fr.zenkaismputilities.wardrobe.PresetLogic.MAX_BODY);
        assertTrue(look.same(BodySettings.look(text)));
    }
}

package fr.zenkaismputilities.render;

import org.junit.Test;
import static org.junit.Assert.*;

public class AuraBlendTest {
    private static final String FLAT =
            "in vec2 uv;\r\n    vec4 finalColor = mix(currentFrameColor, nextFrameColor, fract(speed));\r\n    if (finalColor.a < 0.01) discard;";

    @Test
    public void flatAuraWeighsColorsByAlpha() {
        String text = AuraBlend.smoother(FLAT);
        assertTrue(text.contains("nextFrameColor.rgb * nextFrameColor.a"));
        assertTrue("the rest is kept", text.endsWith("if (finalColor.a < 0.01) discard;"));
        assertEquals(1, text.split("vec4 finalColor =", -1).length - 1);
    }

    @Test
    public void unknownShadersAreLeftAlone() {
        assertNull(AuraBlend.smoother(null));
        assertEquals("void main() {}", AuraBlend.smoother("void main() {}"));
        assertEquals("void main() { discard; }", AuraBlend.change("void main() { discard; }"));
    }

    @Test
    public void threeTextsAreNeededTogether() {
        assertFalse(AuraBlend.knows(null, "", ""));
        assertFalse(AuraBlend.knows("void main() {}", "void main() {}", "void main() {}"));
    }

    @Test
    public void nearlyTheSameTextIsLeftAlone() {
        String seed = "// copie\nvoid main() { fragColor = texture(MaskSampler, uv).a > 0.5 ? vec4(uv, 1.0, 1.0) : vec4(-1.0, -1.0, 0.0, 0.0); }";
        assertEquals(seed, AuraBlend.smoother(seed, seed.replace("copie", "ritual"), "", ""));
    }
}

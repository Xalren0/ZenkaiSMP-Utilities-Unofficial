package fr.zenkaismputilities.body;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import java.util.List;
import org.junit.Test;

public class LayoutTest {
    /** Front of a head of 8 pixels, with its image at this place. */
    private static List<Layout.Box> head(float u0, float v0, float u1, float v1) {
        float a = -0.25f, b = 0.25f, low = 1.5f, high = 2;
        Layout.Side front = new Layout.Side(0, -1, new float[]{a, high, a, u0, v0, b, high, a, u1, v0, b, low, a, u1, v1, a, low, a, u0, v1});
        return List.of(new Layout.Box(Motif.Region.HEAD, a, low, a, b, high, b, List.of(front)));
    }

    @Test
    public void minecraftSkinIsLeftAlone() {
        assertNull(Layout.of(head(8 / 64f, 8 / 64f, 16 / 64f, 16 / 64f), true, 1));
    }

    @Test
    public void sheetFollowsTheImageOfTheBody() {
        Layout layout = Layout.of(head(0, 0.5f, 0.125f, 0.75f), true, 2);
        assertNotNull(layout);
        int[] sheet = new int[BodyPaint.SIDE * BodyPaint.SIDE];
        // Top left corner of the face.
        sheet[64 * BodyPaint.SIDE + 64] = 0xFF123456;
        int[] moved = layout.move(sheet);
        assertEquals(1024, layout.side);
        assertEquals(0xFF123456, moved[512 * 1024]);
        assertEquals(0, moved[64 * 1024 + 64]);
    }
}

package fr.zenkaismputilities.core;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class UpdateNoticeTest {
    @Test
    public void onlyALargerPlainNumberIsAnnounced() {
        assertEquals("2.9", UpdateNotice.newer("2.9", "2.8"));
        assertEquals("2.10", UpdateNotice.newer("2.10", "2.9"));
        assertEquals("2.8.1", UpdateNotice.newer("2.8.1", "2.8"));
        for (String found : new String[] {"2.8", "2.7", "", "3.0-beta", "§c9.9", "9.9 click here", null})
            assertNull(UpdateNotice.newer(found, "2.8"));
    }
}

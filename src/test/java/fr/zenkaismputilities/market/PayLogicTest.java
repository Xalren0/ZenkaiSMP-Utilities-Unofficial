package fr.zenkaismputilities.market;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class PayLogicTest {
    @Test
    public void shortAmountsBecomeWholeNumbers() {
        assertEquals("pay Off_ 1000000000", PayLogic.full("pay Off_ 1b"));
        assertEquals("pay Off_ 10000000", PayLogic.full("pay Off_ 10M"));
        assertEquals("pay Off_ 1500000", PayLogic.full("PAY  Off_   1.5m "));
        assertEquals("pay Off_ 2500", PayLogic.full("pay Off_ 2,5k"));
        assertEquals("pay Off_ 2000000000000", PayLogic.full("pay Off_ 2t"));
    }

    @Test
    public void everythingElseIsLeftAlone() {
        for (String command : new String[]{"pay Off_ 1000", "pay Off_ 1.5", "pay Off_", "pay 10m", "payall Off_ 10m", "msg Off_ 10m", "pay Off_ 10m now",
                "pay Off_ m", "pay Off_ 10mm", "ah sell 10m"}) assertNull(command, PayLogic.full(command));
    }

    @Test
    public void aDoubtSendsNothing() {
        for (String amount : new String[]{"1.500m", "1,000k", "1,000,000m", "0m", "1.2345k", "99999999999b", "1.2.3m"})
            assertEquals(amount, PayLogic.REFUSED, PayLogic.full("pay Off_ " + amount));
    }
}

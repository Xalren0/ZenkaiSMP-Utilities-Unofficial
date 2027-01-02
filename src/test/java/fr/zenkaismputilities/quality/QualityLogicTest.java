package fr.zenkaismputilities.quality;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import java.util.List;
import org.junit.Test;

public class QualityLogicTest {
    private static int card(String name) {
        return QualityLogic.power(name, 16, 8000);
    }

    @Test
    public void theCardSaysWhatAPcCanDo() {
        for (String strong : List.of("NVIDIA GeForce RTX 5090/PCIe/SSE2", "NVIDIA GeForce RTX 3060/PCIe/SSE2", "AMD Radeon RX 6700 XT",
                "NVIDIA GeForce RTX 4070 Laptop GPU/PCIe/SSE2", "AMD Radeon RX 7600")) assertEquals(strong, QualityLogic.STRONG, card(strong));
        for (String good : List.of("NVIDIA GeForce GTX 1060 6GB/PCIe/SSE2", "NVIDIA GeForce GTX 1650/PCIe/SSE2", "AMD Radeon RX 580", "Apple M1",
                "NVIDIA GeForce RTX 3050/PCIe/SSE2", "Intel(R) Arc(TM) A750 Graphics", "Radeon RX 5500 XT", "NVIDIA GeForce RTX 4060 Laptop GPU",
                "Something new")) assertEquals(good, QualityLogic.GOOD, card(good));
        for (String small : List.of("Intel(R) UHD Graphics 620", "Intel(R) Iris(R) Xe Graphics", "AMD Radeon(TM) Graphics", "NVIDIA GeForce MX150",
                "NVIDIA GeForce GT 1030", "AMD Radeon 780M", "AMD Radeon(TM) Vega 8 Graphics", "llvmpipe (LLVM 15)"))
            assertEquals(small, QualityLogic.SMALL, card(small));
    }

    @Test
    public void aSmallProcessorOrLittleMemoryHoldsBack() {
        assertEquals(QualityLogic.SMALL, QualityLogic.power("NVIDIA GeForce RTX 4090", 4, 8000));
        assertEquals(QualityLogic.GOOD, QualityLogic.power("NVIDIA GeForce RTX 4090", 8, 8000));
        assertEquals(QualityLogic.SMALL, QualityLogic.power("NVIDIA GeForce RTX 4090", 16, 2048));
        assertEquals(QualityLogic.GOOD, QualityLogic.power(null, 16, 8000));
    }

    @Test
    public void prettySeesFartherThanFluid() {
        for (int power = 0; power < 3; power++)
            assertTrue(QualityLogic.chunks(QualityLogic.PRETTY, power) > QualityLogic.chunks(QualityLogic.FLUID, power));
    }

    @Test
    public void keepsTheLastStepThatStaysSmooth() {
        assertEquals(1, QualityLogic.best(List.of(140.0, 110.0, 80.0), 100));
        assertEquals(0, QualityLogic.best(List.of(40.0), 100));
        assertEquals("a lucky step after a bad one does not count", 0, QualityLogic.best(List.of(140.0, 80.0, 120.0), 100));
    }

    @Test
    public void averageAndSlowestFrames() {
        QualityLogic.Frames frames = new QualityLogic.Frames();
        for (int i = 0; i < 99; i++) frames.add(10_000_000);
        frames.add(100_000_000);
        assertEquals(91.7, frames.average(), 0.1);
        assertEquals(10, frames.low(), 0.1);
        assertEquals("NVIDIA GeForce RTX 4060", QualityLogic.brief("NVIDIA GeForce RTX 4060/PCIe/SSE2"));
    }
}

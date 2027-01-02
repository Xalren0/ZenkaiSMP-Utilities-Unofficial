package fr.zenkaismputilities.quality;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Fluid or Pretty, without anything from the game: what a PC can do, and what each mode asks for. */
public final class QualityLogic {
    private QualityLogic() {}

    static final String FLUID = "fluid", PRETTY = "pretty";
    /** Strength of a PC. */
    static final int SMALL = 0, GOOD = 1, STRONG = 2;
    /** View distance in chunks, from the lightest to the prettiest. */
    private static final List<Integer> FLUID_STEPS = List.of(5, 6, 8, 10, 12), PRETTY_STEPS = List.of(8, 10, 12, 16, 20);
    /** Step of each strength before any measure. */
    private static final int[] FLUID_START = {0, 2, 4}, PRETTY_START = {0, 2, 3};

    static List<Integer> steps(String mode) {
        return PRETTY.equals(mode) ? PRETTY_STEPS : FLUID_STEPS;
    }

    static int chunks(String mode, int power) {
        return steps(mode).get((PRETTY.equals(mode) ? PRETTY_START : FLUID_START)[power]);
    }

    /** FPS the automatic search wants to keep: Fluid is for smoothness, Pretty only has to stay comfortable. */
    static int aim(String mode) {
        return PRETTY.equals(mode) ? 60 : 100;
    }

    /** Last step above the aim, going up from the lightest; the first one when none gets there. */
    static int best(List<Double> averages, int aim) {
        int best = 0;
        for (int i = 0; i < averages.size() && averages.get(i) >= aim; i++) best = i;
        return best;
    }

    // ------------------------------------------------------------------ PC

    private static final Pattern GEFORCE = Pattern.compile("(rtx|gtx|gt|mx)\\s*(\\d{3,4})"),
            RADEON = Pattern.compile("(?:radeon|rx)[^0-9]*(\\d{3,4})(?!\\d)([ms]?)");

    /** Strength of a PC: its graphics card first, held back by a small processor or little memory. An unknown card is a good one. */
    static int power(String card, int threads, long memoryMb) {
        int most = threads <= 4 || memoryMb < 3000 ? SMALL : threads <= 8 || memoryMb < 4500 ? GOOD : STRONG;
        return Math.min(most, card(card == null ? "" : card.toLowerCase(Locale.ROOT)));
    }

    private static int card(String name) {
        Matcher found = GEFORCE.matcher(name);
        if (found.find()) {
            int number = Integer.parseInt(found.group(2)), series = number / 100, rank = number % 100;
            return switch (found.group(1)) {
                case "rtx" -> rank >= 60 && !name.contains("laptop") || rank >= 70 ? STRONG : GOOD;
                case "gtx" -> series >= 9 && rank >= 50 ? GOOD : SMALL;
                default -> SMALL;
            };
        }
        if (name.contains("arc") && name.contains("intel")) return GOOD;
        if (name.contains("intel") || name.contains("llvmpipe") || name.contains("softpipe") || name.contains("microsoft")) return SMALL;
        found = RADEON.matcher(name);
        if (found.find()) {
            int number = Integer.parseInt(found.group(1));
            // Three digits with an M: the chip of a processor (Radeon 780M).
            if (number < 1000) return found.group(2).isEmpty() && name.contains("rx") && number >= 470 ? GOOD : SMALL;
            return number >= 5600 && number % 1000 >= 600 && found.group(2).isEmpty() ? STRONG : GOOD;
        }
        // "AMD Radeon(TM) Graphics": the one of a processor.
        if (name.contains("radeon") || name.contains("vega")) return SMALL;
        return GOOD;
    }

    /** Name of the card without what follows it: "NVIDIA GeForce RTX 4060/PCIe/SSE2". */
    static String brief(String card) {
        if (card == null || card.isBlank()) return "?";
        String name = card.split("/")[0].replace("(TM)", "").replace("(R)", "").replaceAll("\\s+", " ").trim();
        return name.length() > 32 ? name.substring(0, 32).trim() : name;
    }

    // ------------------------------------------------------------------ measure

    /** Frames of a measure, in microseconds. */
    static final class Frames {
        private int[] micros = new int[4096];
        private int count;
        private long total;

        void add(long nanos) {
            int value = (int) Math.min(Integer.MAX_VALUE, Math.max(1, nanos / 1000));
            if (count == micros.length) micros = Arrays.copyOf(micros, count * 2);
            micros[count++] = value;
            total += value;
        }

        void clear() {
            count = 0;
            total = 0;
        }

        double average() {
            return total == 0 ? 0 : count * 1e6 / total;
        }

        /** FPS of the slowest 1% of the frames: these are the jolts one feels. */
        double low() {
            if (count == 0) return 0;
            int[] sorted = Arrays.copyOf(micros, count);
            Arrays.sort(sorted);
            int slow = Math.max(1, count / 100);
            long sum = 0;
            for (int i = count - slow; i < count; i++) sum += sorted[i];
            return slow * 1e6 / sum;
        }
    }
}

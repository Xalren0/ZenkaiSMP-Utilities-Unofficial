package fr.zenkaismputilities.session;

import com.sun.jna.Memory;
import com.sun.jna.NativeLibrary;
import com.sun.jna.Platform;
import com.sun.jna.Pointer;
import com.sun.jna.ptr.IntByReference;
import com.sun.jna.ptr.LongByReference;
import fr.zenkaismputilities.ZenkaiSMPUtilities;

/** Sleep mode: the game leaves the cores with the most cache (Ryzen X3D) to the other programs. */
final class SleepCores {
    private SleepCores() {}

    private static final Pointer SELF = new Pointer(-1);
    private static final int CACHE = 2;
    /** Cores of the game before, 0: nothing to put back. */
    private static long before;

    static void leave() {
        if (before != 0 || !Platform.isWindows() || !Platform.is64Bit()) return;
        try {
            LongByReference own = new LongByReference(), all = new LongByReference();
            if (call("GetProcessAffinityMask", SELF, own, all) == 0) return;
            long rest = SleepLogic.others(all.getValue(), fast());
            if (rest != 0 && call("SetProcessAffinityMask", SELF, new Pointer(rest)) != 0) before = own.getValue();
        } catch (RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Sleep mode: processor cores unchanged", e);
        }
    }

    static void back() {
        if (before == 0) return;
        try {
            call("SetProcessAffinityMask", SELF, new Pointer(before));
        } catch (RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Sleep mode: processor cores not put back", e);
        }
        before = 0;
    }

    private static int call(String name, Object... with) {
        return NativeLibrary.getInstance("kernel32").getFunction(name).invokeInt(with);
    }

    /** Cores of the largest L3 cache, 0 when they are all equal. */
    private static long fast() {
        IntByReference size = new IntByReference();
        call("GetLogicalProcessorInformationEx", CACHE, Pointer.NULL, size);
        if (size.getValue() <= 0) return 0;
        Memory list = new Memory(size.getValue());
        if (call("GetLogicalProcessorInformationEx", CACHE, list, size) == 0) return 0;
        long mask = 0;
        int most = 0, least = Integer.MAX_VALUE;
        for (long at = 0; at < size.getValue(); ) {
            int length = list.getInt(at + 4);
            if (length <= 0) break;
            if (list.getByte(at + 8) == 3) {
                int cache = list.getInt(at + 12);
                if (cache > most) {
                    most = cache;
                    mask = list.getLong(at + 40);
                }
                least = Math.min(least, cache);
            }
            at += length;
        }
        return most > least ? mask : 0;
    }
}

package fr.zenkaismputilities.camera;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.biome.Biome;

/**
 * Scene of photo mode: time stopped, hour of the day and weather. Only the picture changes, on this PC; the world of the server goes on,
 * and everything comes back on exit because nothing of it was ever written.
 */
public final class PhotoScene {
    private PhotoScene() {}

    public enum Weather { SERVER, CLEAR, RAIN, STORM, SNOW }

    private static final float DAY = 24000, FADE = 0.05f;

    private static boolean frozen;
    private static float partial;
    private static int age, realAge;
    private static boolean drawing;
    /** From 0 to 24, or negative: the one of the server. */
    private static double hour = -1;
    private static Weather weather = Weather.SERVER;
    /** Shown now: the rain comes and goes little by little. */
    private static float rain, thunder;

    /** Back to the world as it is. */
    static void reset() {
        freeze(false);
        hour = -1;
        weather = Weather.SERVER;
        Ambience.choose(null);
    }

    // ------------------------------------------------------------------ time stopped

    public static boolean frozen() {
        return frozen && PhotoMode.active();
    }

    public static void freeze(boolean stop) {
        Minecraft mc = Minecraft.getInstance();
        if (stop == frozen) return;
        frozen = stop;
        partial = mc.getFrameTime();
        age = mc.player == null ? 0 : mc.player.tickCount;
    }

    /** The player must go on living, or the server would close the connection; everything else waits. */
    public static boolean waits(Entity entity) {
        if (!frozen()) return false;
        LocalPlayer me = Minecraft.getInstance().player;
        return entity != me && (me == null || entity != me.getRootVehicle());
    }

    /** Part of a tick shown by this frame of the world. */
    public static float partial(float real) {
        return frozen() ? partial : real;
    }

    /** Around the drawing of the world: the age of the player stays the one of the moment when time stopped. */
    public static void draw(boolean start) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || start == drawing || start && !frozen()) return;
        drawing = start;
        if (start) {
            realAge = me.tickCount;
            me.tickCount = age;
        } else me.tickCount = realAge;
    }

    // ------------------------------------------------------------------ hour

    static double hour() {
        return hour;
    }

    static void hour(double value) {
        hour = value;
    }

    /** Time of the day to show: hour 0 is midnight, and the game starts its days at 6. */
    public static long dayTime(long real) {
        if (hour < 0 || !PhotoMode.active()) return real;
        long day = Math.floorDiv(real, (long) DAY) * (long) DAY;
        return day + (long) ((hour + 18) % 24 / 24 * DAY);
    }

    /** A world whose sun never moves follows the chosen hour too. */
    public static boolean moves() {
        return hour >= 0 && PhotoMode.active() && RenderSystem.isOnRenderThread();
    }

    public static float sun() {
        double part = Mth.frac(dayTime(0) / DAY - 0.25), curve = 0.5 - Math.cos(part * Math.PI) / 2;
        return (float) (part * 2 + curve) / 3;
    }

    // ------------------------------------------------------------------ weather

    static Weather weather() {
        return weather;
    }

    static void weather(Weather value) {
        Minecraft mc = Minecraft.getInstance();
        if (weather == Weather.SERVER && mc.level != null) {
            rain = mc.level.getRainLevel(1);
            thunder = mc.level.getThunderLevel(1);
        }
        weather = value;
    }

    private static boolean wet() {
        return weather.ordinal() >= Weather.RAIN.ordinal();
    }

    /** True when the weather shown is the one of photo mode. */
    public static boolean sky() {
        return weather != Weather.SERVER && PhotoMode.active() && RenderSystem.isOnRenderThread();
    }

    public static float rain() {
        return rain;
    }

    public static float thunder() {
        return thunder;
    }

    public static Biome.Precipitation falls() {
        return weather == Weather.SNOW ? Biome.Precipitation.SNOW : Biome.Precipitation.RAIN;
    }

    static void tick() {
        rain = Mth.approach(rain, wet() ? 1 : 0, FADE);
        thunder = Mth.approach(thunder, weather == Weather.STORM ? 1 : 0, FADE);
        Ambience.tick();
    }
}

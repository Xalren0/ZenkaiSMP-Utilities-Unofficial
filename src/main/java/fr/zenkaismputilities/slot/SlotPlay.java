package fr.zenkaismputilities.slot;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.body.Bodies;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.core.Reflect;
import fr.zenkaismputilities.form.Forms;
import fr.zenkaismputilities.slot.SlotBook.Slot;
import fr.zenkaismputilities.slot.SlotLogic.Need;
import fr.zenkaismputilities.spell.SpellPresets;
import fr.zenkaismputilities.spell.SpellSettings;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.wardrobe.PresetLogic;
import fr.zenkaismputilities.wardrobe.Wardrobe;
import fr.zenkaismputilities.wardrobe.WardrobeSettings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.player.LocalPlayer;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * Puts a character on. What the server lets a player change at any time goes right away: outfit, tattoos, spells, form. The race, the
 * class and the looks only go through the screens of the server, once the player has used a reset: they are filled in, and the player
 * confirms them there. Nothing is ever bought, and no creation is ever sent outside of those screens.
 */
@Mod.EventBusSubscriber(modid = ZenkaiSMPUtilities.ID, value = Dist.CLIENT)
public final class SlotPlay {
    private SlotPlay() {}

    private static final String CREATION = "com.dragonminez.client.gui.character.CharacterCustomizationScreen",
            RACES = "com.dragonminez.client.gui.character.RaceSelectionScreen",
            CLASSES = "com.nonopichy.yggdrasilremake.client.zenkai.gui.ClassChangeScreen";
    private static final String RACE_RESET = "racereset", CLASS_CHANGE = "classchange";
    /** A reset asked and never used is forgotten: a later creation is none of our business. */
    private static final long PATIENCE = 10 * 60_000, GAP = 400;

    /** Character waited for by the next creation screen. */
    private static Slot awaited;
    private static long askedAt;
    /** Screens already filled in: what the player changes there is theirs. */
    private static Screen filled, syncing;

    /** Character being put on, and how far it is. */
    private static Slot going;
    private static int step;
    private static long steppedAt;

    static Need need(Slot slot) {
        Sheet now = SheetApi.read(SheetApi.mine());
        return now == null ? Need.NOTHING : SlotLogic.need(SlotLogic.differences(now, slot.sheet));
    }

    public static void launch(String name) {
        int at = PresetLogic.find(SlotBook.names(), name);
        if (at < 0) {
            say(L.t("No character named %s").formatted(PresetLogic.clean(name)));
            return;
        }
        Slot slot = SlotBook.all().get(at);
        dress(slot);
    }

    /** Everything that needs no reset. */
    static void dress(Slot slot) {
        going = slot.copy();
        step = 0;
        steppedAt = 0;
    }

    static boolean busy() {
        return going != null;
    }

    static boolean waiting(Slot slot) {
        return awaited != null && awaited.name.equals(slot.name);
    }

    static void forget() {
        awaited = null;
    }

    /** After the player's confirmation only: uses one of their resets. The server answers with its own screen. */
    static void ask(Slot slot, Need need) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me == null || need == Need.NOTHING) return;
        awaited = slot.copy();
        askedAt = System.currentTimeMillis();
        filled = null;
        me.connection.sendCommand(need == Need.CLASS ? CLASS_CHANGE : RACE_RESET);
    }

    public static void tick(Minecraft mc) {
        long now = System.currentTimeMillis();
        if (mc.player == null) {
            going = null;
            return;
        }
        if (awaited != null) {
            if (now - askedAt > PATIENCE) awaited = null;
            // The creation is confirmed: the rest of the character follows, as the player asked.
            else if (mc.screen == null && SheetApi.created() && need(awaited) == Need.NOTHING) {
                Slot slot = awaited;
                awaited = null;
                filled = null;
                dress(slot);
            }
        }
        if (going == null || now - steppedAt < GAP) return;
        steppedAt = now;
        Slot slot = going;
        switch (step) {
            case 0 -> {
                if (slot.look != null) Bodies.wearWhole(slot.look);
                if (slot.outfit != null) {
                    WardrobeSettings.SkinPreset preset = new WardrobeSettings.SkinPreset(slot.outfitName.isEmpty() ? slot.name : slot.outfitName);
                    preset.slots = new HashMap<>(slot.outfit);
                    Wardrobe.apply(preset);
                }
                step++;
            }
            case 1 -> {
                if (Wardrobe.busy()) return;
                if (slot.spells != null) {
                    SpellSettings.SpellPreset preset = new SpellSettings.SpellPreset(slot.spellsName.isEmpty() ? slot.name : slot.spellsName);
                    preset.slots = new ArrayList<>(slot.spells);
                    SpellPresets.apply(preset);
                }
                step++;
            }
            case 2 -> {
                if (SpellPresets.busy()) return;
                if (!slot.form.isEmpty()) Forms.launch(slot.form);
                going = null;
                say((need(slot) == Need.NOTHING ? L.t("You are now %s")
                        : L.t("%s: race, class and looks need a reset. Open the character slots to use one.")).formatted(slot.name));
            }
            default -> going = null;
        }
    }

    // ------------------------------------------------------------------ screens of the server

    @SubscribeEvent
    public static void onOpening(ScreenEvent.Opening event) {
        Screen screen = event.getNewScreen();
        if (awaited == null || screen == null || screen == filled) return;
        try {
            switch (screen.getClass().getName()) {
                case RACES -> {
                    int at = SheetApi.races().indexOf(awaited.sheet.race);
                    if (at >= 0) Reflect.set(screen, "selectedRaceIndex", at);
                    filled = screen;
                }
                case CREATION -> {
                    Object sheet = Reflect.get(screen, "character");
                    Sheet now = SheetApi.read(sheet);
                    // The wish of Shenron opens the same screen without its first page: the race stays.
                    if (now == null || !now.race.equals(awaited.sheet.race)) return;
                    SheetApi.write(sheet, awaited.sheet, true);
                    filled = syncing = screen;
                }
                case CLASSES -> {
                    Object data = Reflect.get(screen, "data");
                    if (((List<?>) Reflect.get(data, "classes")).contains(awaited.sheet.cls)) Reflect.set(screen, "selecionada", awaited.sheet.cls);
                    filled = screen;
                }
                default -> { }
            }
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            awaited = null;
            ZenkaiSMPUtilities.LOGGER.warn("Creation screen not filled in", e);
        }
    }

    /** The same message as a click on any choice of this screen: otherwise the answer to the previous page would put the usual looks back. */
    @SubscribeEvent
    public static void onInit(ScreenEvent.Init.Post event) {
        if (syncing == null || event.getScreen() != syncing) return;
        syncing = null;
        try {
            Reflect.call(event.getScreen(), "syncCharacter");
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            ZenkaiSMPUtilities.LOGGER.warn("Creation screen not filled in", e);
        }
    }

    private static void say(String text) {
        LocalPlayer me = Minecraft.getInstance().player;
        if (me != null) me.displayClientMessage(Ui.text("[Zenkai] " + text), false);
    }
}

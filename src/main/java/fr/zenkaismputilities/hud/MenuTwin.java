package fr.zenkaismputilities.hud;

import fr.zenkaismputilities.ZenkaiSMPUtilities;
import fr.zenkaismputilities.core.Reflect;
import java.lang.reflect.Field;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

/**
 * Character of the ZenkaiExtra menus (V key, Escape): a double of the player, with another identifier. Anything stored per player was
 * therefore never found for it: /skins, accessories, halo, cape. Here, the double answers for the real player.
 */
public final class MenuTwin {
    private MenuTwin() {}

    private static final String TWIN = "com.nonopichy.yggdrasilremake.client.zenkai.esc.EscPlayerPresentation$Sosia";
    /** Field of the real identifier, for the class of the double only; null for all other players. */
    private static final ClassValue<Field[]> OWNER = new ClassValue<>() {
        @Override
        protected Field[] computeValue(Class<?> type) {
            if (type.getName().equals(TWIN)) try {
                return new Field[]{Reflect.field(type, "realUuid")};
            } catch (NoSuchFieldException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Character menu changed, its cosmetics are not shown", e);
            }
            return new Field[0];
        }
    };

    /** The real player behind a double; any other player is returned as is. */
    public static Player real(Player player) {
        if (player == null) return null;
        Field[] owner = OWNER.get(player.getClass());
        if (owner.length == 0) return player;
        try {
            UUID id = (UUID) owner[0].get(player);
            Player me = Minecraft.getInstance().player, found = me != null && me.getUUID().equals(id) ? me
                    : player.level().getPlayerByUUID(id);
            return found == null ? player : found;
        } catch (IllegalAccessException e) {
            return player;
        }
    }
}

package fr.zenkaismputilities;

import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;

import java.lang.reflect.Field;
import java.util.UUID;

/**
 * Personnage des menus de ZenkaiExtra (touche V, Échap) : un double du joueur, avec un autre identifiant. Tout ce qui est rangé par joueur
 * n'était donc jamais trouvé pour lui : /skins, accessoires, halo, cape. Ici, le double répond pour le vrai joueur.
 */
public final class MenuTwin {
    private MenuTwin() {}

    private static final String TWIN = "com.nonopichy.yggdrasilremake.client.zenkai.esc.EscPlayerPresentation$Sosia";
    /** Champ du vrai identifiant, pour la classe du double seulement ; null pour tous les autres joueurs. */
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

    /** Le vrai joueur derrière un double ; tout autre joueur est rendu tel quel. */
    public static Player real(Player player) {
        if (player == null) return null;
        Field[] owner = OWNER.get(player.getClass());
        if (owner.length == 0) return player;
        try {
            UUID id = (UUID) owner[0].get(player);
            Player me = Minecraft.getInstance().player, found = me != null && me.getUUID().equals(id) ? me : player.level().getPlayerByUUID(id);
            return found == null ? player : found;
        } catch (IllegalAccessException e) {
            return player;
        }
    }
}

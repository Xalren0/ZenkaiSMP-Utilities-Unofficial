package fr.zenkaismputilities;

import net.minecraft.client.gui.screens.Screen;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Molette dans les menus à pages du serveur (Time Rifts, farms, boutiques, dialogues...). La page est changée dans le menu lui-même :
 * aucun clic n'est simulé, donc rien ne peut être acheté ni lancé par erreur. Les menus où la molette sert déjà gardent leur effet.
 * Chaque menu range ses pages à sa façon : un nouveau menu à pages de ZenkaiExtra est à ajouter ici.
 */
public final class PageWheel {
    private PageWheel() {}

    private static final String EXTRA = "com.nonopichy.yggdrasilremake.client.", GUI = EXTRA + "zenkai.gui.",
            RIFTS = GUI + "RiftMenuScreen", VOVO = GUI + "VovoMenuScreen", SHOP = GUI + "ShopMenuScreen", EGGS = GUI + "EggMerchantScreen",
            PROFILE = GUI + "ProfileScreen", FARMS = GUI + "FarmMenuScreen",
            TALK = EXTRA + "zenkai.dialogo.TelaDialogo", LESSON = EXTRA + "zenkai.tutorial.GokuLessonScreen",
            FUSION = EXTRA + "zenkai.fusao.FusaoMenuScreen", GUIDE = EXTRA + "zenkai.guia.TelaGuia",
            STASH = EXTRA + "market.StashScreen", CLIENT = EXTRA + "market.MarketClient", DATA = EXTRA + "market.MarketClientData";
    /** Un pavé tactile envoie beaucoup de petits crans : une page à la fois. Les pages demandées au serveur vont moins vite. */
    private static final long PAUSE_MS = 70, ASK_MS = 350;
    /** Pages demandées au serveur, ou lues une par une : jamais plusieurs d'un coup. */
    private static final Set<String> SLOW = Set.of(STASH, PROFILE, TALK, LESSON);
    /** Menus qui font déjà leur propre bruit de page. */
    private static final Set<String> NOISY = Set.of(GUIDE, FARMS, TALK);
    /** Menus différents de ceux connus : laissés tranquilles. */
    private static final Set<String> BROKEN = new HashSet<>();
    private static long last, pause;
    /** Chapitre verrouillé de /farms : le menu l'explique, sans changer de page. */
    private static boolean refused;

    @SubscribeEvent
    public static void onScroll(ScreenEvent.MouseScrolled.Pre event) {
        Screen screen = event.getScreen();
        String type = screen.getClass().getName();
        int step = -(int) Math.signum(event.getDeltaY());
        if (step == 0 || !type.startsWith(EXTRA) || BROKEN.contains(type) || !Settings.get().pageWheel) return;
        long now = System.currentTimeMillis();
        if (now - last < pause && now >= last) return;
        try {
            refused = false;
            if (!turn(screen, type, step)) return;
            last = now;
            pause = SLOW.contains(type) || refused ? ASK_MS : PAUSE_MS;
            if (!NOISY.contains(type)) Sfx.click();
            event.setCanceled(true);
        } catch (ReflectiveOperationException | RuntimeException e) {
            BROKEN.add(type);
            ZenkaiSMPUtilities.LOGGER.info("No page wheel in {}: {}", type, e.toString());
        }
    }

    /** Vrai si la page a changé. */
    private static boolean turn(Screen screen, String type, int step) throws ReflectiveOperationException {
        return switch (type) {
            case RIFTS -> move(screen, "page", step, pages(((List<?>) Reflect.get(screen, "entries")).size(), 3));
            case VOVO -> (int) Reflect.get(screen, "aba") == 0 && move(screen, "page", step, pages(((List<?>) Reflect.call(screen, "visiveis")).size(), 12));
            case FUSION -> move(screen, "pagina", step, pages(((List<?>) Reflect.call(screen, "itensDaAba")).size(), 3));
            case EGGS -> move(screen, "pagina", step, (int) Reflect.call(screen, "paginas"));
            case SHOP -> {
                int before = (int) Reflect.call(screen, "pagina");
                Reflect.method(screen.getClass(), "virar", int.class).invoke(screen, step);
                yield (int) Reflect.call(screen, "pagina") != before;
            }
            case GUIDE -> {
                int page = (int) Reflect.get(screen, "atual") + step;
                if (page < 0 || page >= ((List<?>) Reflect.get(screen, "paginas")).size()) yield false;
                Reflect.method(screen.getClass(), "irPara", int.class).invoke(screen, page);
                yield true;
            }
            case FARMS -> farms(screen, step);
            case TALK -> talk(screen, step);
            case LESSON -> {
                Object lines = Reflect.get(screen, "lines");
                int each = (int) Reflect.get(screen, "perPage");
                yield lines != null && each > 0 && move(screen, "page", step, pages(((List<?>) lines).size(), each));
            }
            case STASH -> stash(screen, step);
            case PROFILE -> profile(screen, step);
            default -> false;
        };
    }

    /** Chapitres de /farms, par la même méthode que ses flèches : un chapitre verrouillé le reste. */
    private static boolean farms(Screen screen, int step) throws ReflectiveOperationException {
        int before = (int) Reflect.get(screen, "saga"), wanted = before + step;
        if (wanted < 0 || wanted >= ((List<?>) Reflect.get(Reflect.get(screen, "dados"), "capitulos")).size()) return false;
        Reflect.method(screen.getClass(), "mudar", int.class).invoke(screen, step);
        refused = (int) Reflect.get(screen, "saga") == before;
        return true;
    }

    /** Dialogues : jamais au-delà de la dernière page, où avancer répond, lance un combat ou ferme. */
    private static boolean talk(Screen screen, int step) throws ReflectiveOperationException {
        int page = (int) Reflect.get(screen, "pagina") + step;
        if (page < 0 || page >= ((List<?>) Reflect.get(screen, "paginas")).size()) return false;
        Reflect.call(screen, step > 0 ? "avancar" : "voltar");
        return true;
    }

    /** Objets rendus par l'AH : la molette fait défiler la page, et passe à la suivante une fois au bout. */
    private static boolean stash(Screen screen, int step) throws ReflectiveOperationException {
        Class<?> data = Class.forName(DATA);
        float scroll = (float) Reflect.get(screen, "scroll");
        int end = (int) Reflect.method(screen.getClass(), "maxScroll", int.class).invoke(screen, ((List<?>) Reflect.field(data, "stash").get(null)).size());
        int page = (int) Reflect.field(data, "stashPage").get(null) + step;
        if (step > 0 ? scroll < end - 0.5f : scroll > 0.5f) return false;
        if (page < 0 || page >= (int) Reflect.call(screen, "pages")) return false;
        Reflect.set(screen, "scroll", 0f);
        Reflect.method(Class.forName(CLIENT), "stashPage", int.class).invoke(null, page);
        return true;
    }

    /** Listes de profils : pareil, au bout de la liste seulement. */
    private static boolean profile(Screen screen, int step) throws ReflectiveOperationException {
        int tab = (int) Reflect.get(screen, "aba");
        if (tab != 1 && tab != 2) return false;
        Object list = Reflect.get(screen, tab == 1 ? "paginaLores" : "paginaRep");
        if (list == null) return false;
        Object bar = Reflect.call(screen, "rolagemAtiva");
        double scroll = (double) Reflect.get(bar, "scroll");
        if (step > 0 ? scroll < (int) Reflect.get(bar, "maxScroll") - 0.5 : scroll > 0.5) return false;
        int page = (int) Reflect.get(list, "page") + step;
        if (page < 0 || step > 0 && !(boolean) Reflect.get(list, "hasNext")) return false;
        Reflect.method(screen.getClass(), "pedirPagina", boolean.class, int.class).invoke(screen, tab == 1, page);
        return true;
    }

    private static int pages(int size, int each) {
        return Math.max(1, (size + each - 1) / each);
    }

    private static boolean move(Screen screen, String name, int step, int pages) throws ReflectiveOperationException {
        int page = (int) Reflect.get(screen, name) + step;
        if (page < 0 || page >= pages) return false;
        Reflect.set(screen, name, page);
        return true;
    }
}

package fr.zenkaismputilities;

import java.util.List;

/** Ajouté à BufferBuilder : une place réservée est remplie plus tard, par {@link CrowdWork}. */
public interface CrowdBuffer {
    /** Vrai si une face entière peut être écrite maintenant, à un format connu. */
    boolean zenkaismp$ready();

    /** Réserve la place de ces faces et rend son adresse. À demander seulement si le tampon est prêt. */
    long zenkaismp$reserve(int quads);

    /** Vrai si les sommets sont au format agrandi d'Oculus. */
    boolean zenkaismp$extended();

    /** Travaux qui écrivent encore dans ce tampon. */
    List<CrowdWork> zenkaismp$works();

    /** Faces calculées à part, à recopier ici dans cet ordre. */
    List<LateWork> zenkaismp$late();

    /** Comme zenkaismp$reserve, sans recopier d'abord ce qui attend : pour LateWork seulement. */
    long zenkaismp$append(int quads);
}

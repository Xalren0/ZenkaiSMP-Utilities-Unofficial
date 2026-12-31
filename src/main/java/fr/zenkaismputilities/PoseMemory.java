package fr.zenkaismputilities;

/**
 * Pose gardée par GeckoLib pour chaque joueur. Elle est rangée par nom d'os : quand le modèle change (Oozaru, fusion), l'ancienne pose
 * resterait sur le nouveau corps, et une horloge qui recule la prolongerait à l'envers, tête loin du corps. Dans ces deux cas, on l'oublie.
 */
public interface PoseMemory {
    /** head : la tête du modèle dessiné ; time : horloge de l'animation. */
    void zenkaismp$follow(Object head, double time);

    /** Un os dont on peut effacer les marques laissées par un dessin précédent. */
    interface Bone {
        void zenkaismp$clean();
    }
}

package fr.zenkaismputilities.render.fast;

/**
 * Pose kept by GeckoLib for each player. It is stored by bone name: when the model changes (Oozaru, fusion), the former pose would stay
 * on the new body, and a clock going back would extend it backwards, with the head far from the body. In both cases, it is forgotten.
 */
public interface PoseMemory {
    /** head: the head of the model drawn; time: animation clock. */
    void zenkaismp$follow(Object head, double time);

    /** A bone whose marks left by a previous draw can be cleared. */
    interface Bone {
        void zenkaismp$clean();
    }
}

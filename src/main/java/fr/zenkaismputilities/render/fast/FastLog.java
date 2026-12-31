package fr.zenkaismputilities.render.fast;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Log of the fast rendering. Apart from the main class: it is used before the game exists, and by tests that run without it. */
public final class FastLog {
    private FastLog() {}

    public static final Logger LOG = LogManager.getLogger("ZenkaiSMP Utilities (Unofficial)");
}

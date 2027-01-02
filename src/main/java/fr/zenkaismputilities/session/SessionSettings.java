package fr.zenkaismputilities.session;

import fr.zenkaismputilities.core.Section;

/** Dashboard: its panel on the screen, and what it shows. */
public final class SessionSettings extends Section {
    /** The panel stays on the screen; the dashboard itself opens with its key or /zmpudash. */
    public boolean dashPanel;
    /** Lines of the panel. */
    public boolean dashTimers = true, dashMoney = true, dashTp = true, dashMastery = true;

    @Override
    public void sanitize() {}
}

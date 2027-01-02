package fr.zenkaismputilities.session;

import fr.zenkaismputilities.core.Section;
import java.util.ArrayList;
import java.util.List;

/** Dashboard: its panel on the screen, and what it shows. */
public final class SessionSettings extends Section {
    /** The panel stays on the screen; the dashboard itself opens with its key or /zmpudash. */
    public boolean dashPanel;
    /** Lines of the panel. */
    public boolean dashTimers = true, dashMoney = true, dashTp = true, dashMastery = true;

    /** Panels of one activity each (TimerPanels), by their identifier. */
    public List<String> timerPanels = new ArrayList<>();

    @Override
    public void sanitize() {
        List<String> known = TimerPanels.ALL.stream().map(TimerPanels.Kind::id).toList();
        timerPanels = timerPanels == null ? new ArrayList<>() : new ArrayList<>(timerPanels.stream().filter(known::contains).distinct().toList());
    }
}

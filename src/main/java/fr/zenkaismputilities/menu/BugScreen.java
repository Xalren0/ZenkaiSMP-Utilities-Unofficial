package fr.zenkaismputilities.menu;

import fr.zenkaismputilities.core.BugReport;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Theme;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.util.FormattedCharSequence;

/** "Report a bug": the player sees everything the text holds before copying it. */
public final class BugScreen extends ZScreen {
    private static final int LINE = 10;

    private final Screen parent;
    private final String report = BugReport.text();
    private List<FormattedCharSequence> lines = List.of();
    private int x, y, w, h, scroll;
    private boolean copied;

    public BugScreen(Screen parent) {
        super(L.t("Report a bug"));
        this.parent = parent;
    }

    private int rows() {
        return (h - 84) / LINE;
    }

    private int most() {
        return Math.max(0, lines.size() - rows());
    }

    @Override
    protected void init() {
        w = Math.min(380, width - 16);
        h = Math.min(260, height - 8);
        x = (width - w) / 2;
        y = (height - h) / 2;
        lines = Ui.split(report.replace("```\n", "").replace("\n```", ""), w - 32);
        scroll = Math.min(scroll, most());
        int half = (w - 28) / 2;
        addRenderableWidget(new Ui.Btn(x + 10, y + h - 24, half, copied ? L.t("Copied! Paste it on Discord") : L.t("Copy the text"),
                "", () -> {
            minecraft.keyboardHandler.setClipboard(report);
            copied = true;
            rebuildWidgets();
        }).lit(copied));
        addRenderableWidget(new Ui.Btn(x + 18 + half, y + h - 24, half, L.t("Back"), "", this::onClose));
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double deltaX, double deltaY) {
        scroll = Math.max(0, Math.min(most(), scroll - (int) Math.signum(deltaY) * 3));
        return true;
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        g.fill(0, 0, width, height, Theme.veil(0xB0000000));
        Ui.frame(g, x, y, w, h);
        Ui.banner(g, x + w / 2, y + 7, 220, L.t("Report a bug"));
        Ui.center(g, L.t("Say what you were doing, then paste this text."), x + w / 2, y + 30, w - 20, Ui.TEXT);
        g.fill(x + 10, y + 44, x + w - 10, y + h - 32, 0xFF0E0D0C);
        for (int i = 0; i < rows() && i + scroll < lines.size(); i++)
            Ui.draw(g, lines.get(i + scroll), x + 14, y + 48 + i * LINE, Ui.MUTED);
        Ui.scrollbar(g, x + w - 14, y + 46, h - 80, scroll, most());
    }
}

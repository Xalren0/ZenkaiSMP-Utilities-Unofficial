package fr.zenkaismputilities.body;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Random;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.resources.ResourceLocation;
import org.lwjgl.glfw.GLFW;

/** Tattoo creator: shapes taken on the right, laid on the skin on the left, then moved, sized and turned with the mouse. */
final class CreatorScreen extends ZScreen {
    private static final int W = 384, H = 236, BOARD = 160, CELL = 24, COLUMNS = 8, LINES = 3, INK = 10, GRIP = 4, UNDO = 40, CENTER = 48;
    private static final int FREE = -1, MOVE = 0, CORNER = 1, WIDE = 2, TALL = 3, VIEW = 4;
    /** Far enough to reach the largest shapes from outside, close enough for the smallest ones. */
    private static final double FAR = 0.35, USUAL = 0.88, NEAR = 5;
    /** After the inks and the eraser: opens the sliders. */
    private static final int MIX = Design.ERASER + 1;

    private final Screen parent;
    private final int slot;
    private Design design;
    private final Deque<Design> before = new ArrayDeque<>();
    private int left, top, tab, scroll, picked = -1;
    /** Changes, to know when the image has to be painted again. */
    private int number;
    private int color;
    private final Mixer mixer = new Mixer();
    private boolean mixing;
    private String said;

    /** What the mouse holds, and how it was when it was taken. */
    private int held = FREE;
    private Design.Copy copy;
    private double downX, downY, holdX, holdY, holdWide, holdTall;
    private boolean moved;

    /** How close the board is seen, and the place of the design that is in its middle. */
    private double zoom = USUAL, lookX = 0.5, lookY = 0.5;

    CreatorScreen(Screen parent, int slot) {
        super(L.t("Tattoo creator"));
        this.parent = parent;
        this.slot = slot;
        Design kept = Bodies.designs().get(slot);
        design = kept == null ? new Design() : kept.copy();
    }

    /** Shapes of each tab. */
    private int count() {
        return switch (tab) {
            case 0 -> Shape.SIMPLE;
            case 1 -> Shape.LETTERS;
            default -> DRAWINGS.length;
        };
    }

    private static final int[] DRAWINGS = java.util.stream.IntStream.range(1, Motif.COUNT).map(i -> Shape.of(Motif.of(i))).filter(Shape::known).toArray();

    private int shape(int i) {
        return tab == 0 ? i : tab == 1 ? Shape.SIMPLE + i : DRAWINGS[i];
    }

    private int boardX() {
        return left + 10;
    }

    private int boardY() {
        return top + 28;
    }

    private int right() {
        return left + 180;
    }

    private int gridY() {
        return top + 48;
    }

    private int inkY() {
        return gridY() + LINES * CELL + 4;
    }

    private Design.Piece piece() {
        return picked >= 0 && picked < design.pieces.size() ? design.pieces.get(picked) : null;
    }

    // ------------------------------------------------------------------ changes

    private void save() {
        before.push(design.copy());
        if (before.size() > UNDO) before.removeLast();
        said = null;
    }

    private void undo() {
        if (before.isEmpty()) return;
        design = before.pop();
        picked = Math.min(picked, design.pieces.size() - 1);
        number++;
        rebuildWidgets();
    }

    private void change(Runnable what) {
        save();
        what.run();
        number++;
        rebuildWidgets();
    }

    private void add(Design.Piece piece) {
        if (design.pieces.size() >= Design.MOST) {
            said = L.t("%s shapes at most: remove one first.").formatted(Design.MOST);
            return;
        }
        change(() -> {
            design.pieces.add(piece);
            picked = design.pieces.size() - 1;
        });
    }

    private void remove() {
        if (piece() != null) change(() -> {
            design.pieces.remove(picked);
            picked = -1;
        });
    }

    private void twin() {
        Design.Piece piece = piece();
        if (piece == null) return;
        Design.Piece twin = piece.copy();
        twin.move(twin.centerX() + 0.06, twin.centerY() + 0.06);
        add(twin);
    }

    /** by: 1 above the next one, -1 under it. */
    private void layer(int by) {
        int to = picked + by;
        if (piece() == null || to < 0 || to >= design.pieces.size()) return;
        change(() -> {
            java.util.Collections.swap(design.pieces, picked, to);
            picked = to;
        });
    }

    private void paste() {
        Design read = Design.read(minecraft.keyboardHandler.getClipboard());
        if (read == null) said = L.t("No tattoo code was copied.");
        else change(() -> {
            design = read;
            picked = -1;
        });
    }

    // ------------------------------------------------------------------ widgets

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        int x = right(), third = (COLUMNS * CELL - 4) / 3, half = (COLUMNS * CELL - 2) / 2;
        String[] tabs = {L.t("Shapes"), L.t("Letters"), L.t("Drawings")};
        for (int i = 0; i < 3; i++) {
            int to = i;
            addRenderableWidget(new Ui.Btn(x + i * (third + 2), top + 28, third, tabs[i], "", () -> {
                tab = to;
                scroll = 0;
                rebuildWidgets();
            }).lit(tab == i));
        }
        int y = inkY() + 17;
        Design.Piece piece = piece();
        if (mixing) {
            mixer.add(this::addRenderableWidget, x, y, half * 2 + 2, this::save, rgb -> {
                color = Design.free(rgb);
                if (piece() != null) piece().color = color;
                number++;
            });
            addRenderableWidget(new Ui.Btn(x, y + Mixer.ROWS * Mixer.ROW, half * 2 + 2, L.t("Done"), "", () -> {
                mixing = false;
                rebuildWidgets();
            }));
        } else if (piece != null) {
            addRenderableWidget(new Ui.Btn(x, y, half * 2 + 2, L.t("Repeat"), BodyNames.repeat(piece.repeat), () -> change(() ->
                    piece.repeat = (piece.repeat + (hasShiftDown() ? Design.REPEATS - 1 : 1)) % Design.REPEATS))
                    .tip(L.t("The same shape several times, around the middle: what you do on one is done on all of them.")));
            addRenderableWidget(new Ui.Btn(x, y += 18, half, L.t("Flip"), "", () -> change(() -> piece.flip = !piece.flip)));
            addRenderableWidget(new Ui.Btn(x + half + 2, y, half, L.t("Same one again"), "", this::twin));
            addRenderableWidget(new Ui.Btn(x, y += 18, half, L.t("Above"), "", () -> layer(1)));
            addRenderableWidget(new Ui.Btn(x + half + 2, y, half, L.t("Below"), "", () -> layer(-1)));
            addRenderableWidget(new Ui.Btn(x, y + 18, half * 2 + 2, L.t("Remove this shape"), "", this::remove));
        } else {
            addRenderableWidget(new Ui.Btn(x, y, half * 2 + 2, L.t("Start over"), "", () -> change(() -> {
                design = new Design();
                picked = -1;
            })));
            addRenderableWidget(new Ui.Btn(x, y + 18, half, L.t("Copy its code"), "", () -> {
                if (design.empty()) return;
                minecraft.keyboardHandler.setClipboard(design.code());
                said = L.t("Code copied: paste it to a friend.");
            }).tip(L.t("A short text with your whole tattoo. Your friends paste it here to have the same one.")));
            addRenderableWidget(new Ui.Btn(x + half + 2, y + 18, half, L.t("Paste a code"), "", this::paste));
        }
        int wide = (BOARD - 2) / 2;
        addRenderableWidget(new Ui.Btn(boardX(), top + H - 22, wide, L.t("Undo"), "", this::undo));
        addRenderableWidget(new Ui.Btn(boardX() + wide + 2, top + H - 22, wide, L.t("Surprise!"), "", () -> change(() -> {
            design = Surprise.make(new Random());
            picked = -1;
        })).tip(L.t("A tattoo made by chance. Click until you like one, then change it.")));
        addRenderableWidget(new Ui.Btn(x, top + H - 22, half * 2 + 2, L.t("Wear it"), "", this::onClose).lit(!design.empty()));
    }

    /** Kept whatever closes the page. */
    @Override
    public void removed() {
        Bodies.keep(slot, design);
        Bodies.show(null);
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ mouse

    private double boardX(double mx) {
        return ((mx - boardX()) / BOARD - 0.5) / zoom + lookX;
    }

    private double boardY(double my) {
        return ((my - boardY()) / BOARD - 0.5) / zoom + lookY;
    }

    /** On the screen, from a place of the design. */
    private double screenX(double x) {
        return boardX() + ((x - lookX) * zoom + 0.5) * BOARD;
    }

    private double screenY(double y) {
        return boardY() + ((y - lookY) * zoom + 0.5) * BOARD;
    }

    /** What is under the mouse stays there. */
    private void zoom(double to, double mx, double my) {
        double x = boardX(mx), y = boardY(my);
        zoom = Math.max(FAR, Math.min(NEAR, to));
        look(lookX + x - boardX(mx), lookY + y - boardY(my));
    }

    private void look(double x, double y) {
        lookX = Math.max(-0.2, Math.min(1.2, x));
        lookY = Math.max(-0.2, Math.min(1.2, y));
    }

    private boolean usual() {
        return zoom == USUAL && lookX == 0.5 && lookY == 0.5;
    }

    private boolean onCenter(double mx, double my) {
        return !usual() && mx >= boardX() + BOARD - CENTER && mx < boardX() + BOARD && my >= boardY() && my < boardY() + 12;
    }

    private boolean onBoard(double mx, double my) {
        return mx >= boardX() && my >= boardY() && mx < boardX() + BOARD && my < boardY() + BOARD;
    }

    /** From the middle of a shape, along its sides, in parts of the board. */
    private static double[] inside(Design.Piece piece, double x, double y) {
        double dx = x - piece.centerX(), dy = y - piece.centerY(), cos = Math.cos(piece.turn()), sin = Math.sin(piece.turn());
        return new double[]{dx * cos + dy * sin, dy * cos - dx * sin};
    }

    /** Handle of the picked shape under the mouse. */
    private int grip(double x, double y) {
        Design.Piece piece = piece();
        if (piece == null) return FREE;
        double[] in = inside(piece, x, y);
        double w = piece.width() / 2, h = piece.height() / 2, near = (GRIP + 2.0) / BOARD / zoom;
        if (Math.hypot(in[0] - w, in[1] - h) < near) return CORNER;
        if (Math.hypot(in[0] - w, in[1]) < near) return WIDE;
        return Math.hypot(in[0], in[1] - h) < near ? TALL : FREE;
    }

    private boolean take(int i, double x, double y) {
        Design.Piece piece = design.pieces.get(i);
        // A thin shape is as easy to take as a large one.
        double least = 5.0 / BOARD / zoom;
        Design.Copy[] copies = Design.copies(piece);
        for (int k = copies.length - 1; k >= 0; k--) {
            double px = copies[k].x(x, y), py = copies[k].y(x, y);
            double[] in = inside(piece, px, py);
            if (Math.abs(in[0]) > Math.max(least, piece.width() / 2) || Math.abs(in[1]) > Math.max(least, piece.height() / 2)) continue;
            picked = i;
            copy = copies[k];
            held = MOVE;
            holdX = piece.centerX() - px;
            holdY = piece.centerY() - py;
            return true;
        }
        return false;
    }

    private int cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - right()) / CELL), r = (int) Math.floor((my - gridY()) / CELL), i = (r + scroll) * COLUMNS + c;
        return c >= 0 && c < COLUMNS && r >= 0 && r < LINES && i < count() ? shape(i) : -1;
    }

    private int inkAt(double mx, double my) {
        int i = (int) Math.floor((mx - right()) / INK);
        return my >= inkY() && my < inkY() + INK && i >= 0 && i <= MIX ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        int cell = cellAt(mx, my), ink = inkAt(mx, my);
        if (button == 0 && cell >= 0) {
            Design.Piece piece = new Design.Piece(cell);
            piece.color = color;
            add(piece);
            Sfx.click();
            return true;
        }
        if (button == 0 && ink == MIX) {
            mixing = !mixing;
            mixer.start(color == Design.ERASER ? 0 : Design.rgb(color));
            Sfx.click();
            rebuildWidgets();
            return true;
        }
        if (button == 0 && ink >= 0) {
            color = ink;
            mixing = false;
            if (piece() != null) change(() -> piece().color = ink);
            else rebuildWidgets();
            Sfx.click();
            return true;
        }
        if (!onBoard(mx, my)) return false;
        if (onCenter(mx, my)) {
            zoom = USUAL;
            lookX = lookY = 0.5;
            Sfx.click();
            return true;
        }
        double x = boardX(mx), y = boardY(my);
        int last = picked;
        moved = false;
        downX = mx;
        downY = my;
        held = button == 0 ? grip(x, y) : button == 1 ? FREE : VIEW;
        if (held == VIEW) return true;
        if (held != FREE) {
            holdWide = piece().width();
            holdTall = piece().height();
            return true;
        }
        picked = -1;
        // The picked one first: it can be moved even under another one.
        if (last >= 0 && last < design.pieces.size() && button == 0 && take(last, x, y)) return true;
        for (int i = design.pieces.size() - 1; i >= 0 && picked < 0; i--) take(i, x, y);
        // Nothing there, or the right button: the view follows the mouse.
        if (button != 0 || picked < 0) held = VIEW;
        if (piece() != null) {
            color = piece().color;
            if (color != Design.ERASER) mixer.start(Design.rgb(color));
        }
        if (picked != last) rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        Design.Piece piece = piece();
        if (held == VIEW) {
            moved |= Math.hypot(mx - downX, my - downY) > 2;
            if (moved) look(lookX - dx / BOARD / zoom, lookY - dy / BOARD / zoom);
            return true;
        }
        if (held == FREE || piece == null) return super.mouseDragged(mx, my, button, dx, dy);
        if (!moved) save();
        moved = true;
        double x = boardX(mx), y = boardY(my);
        if (held == MOVE) piece.move(snap(copy.x(x, y) + holdX), snap(copy.y(x, y) + holdY));
        else {
            double[] in = inside(piece, x, y);
            if (held == WIDE) piece.resize(Math.abs(in[0]) * 2, holdTall);
            else if (held == TALL) piece.resize(holdWide, Math.abs(in[1]) * 2);
            else {
                double ax = x - piece.centerX(), ay = y - piece.centerY(), k = Math.hypot(ax, ay) * 2 / Math.hypot(holdWide, holdTall);
                piece.resize(holdWide * k, holdTall * k);
                piece.turn(Math.atan2(ay, ax) - Math.atan2(holdTall, holdWide));
            }
        }
        number++;
        return true;
    }

    /** The middle attracts a little: straight drawings are easy. */
    private double snap(double place) {
        return Math.abs(place - 0.5) < 0.0125 / zoom ? 0.5 : place;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        // A right click removes the shape, a right drag only moves the view.
        if (held == VIEW && button == 1 && !moved) remove();
        held = FREE;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        // Some systems turn a wheel sideways while Shift is held.
        int by = (int) Math.signum(dy == 0 ? dx : dy);
        Design.Piece piece = piece();
        if (onBoard(mx, my) && !hasShiftDown()) {
            if (held == FREE || held == VIEW) zoom(zoom * Math.pow(1.2, by), mx, my);
        } else if (onBoard(mx, my) && piece != null && by != 0) {
            save();
            piece.grow(by);
            number++;
        } else if (!onBoard(mx, my)) scroll = Math.max(0, Math.min((count() + COLUMNS - 1) / COLUMNS - LINES, scroll - by));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        // By the letter written on the key, whatever the keyboard.
        String name = GLFW.glfwGetKeyName(key, scan);
        if (hasControlDown() && "z".equalsIgnoreCase(name)) undo();
        else if (hasControlDown() && isCopy(key)) twin();
        else if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) remove();
        else if (piece() != null && !mixing && key >= GLFW.GLFW_KEY_RIGHT && key <= GLFW.GLFW_KEY_UP) nudge(key);
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    /** One step at a time; with Shift, the shape turns or changes its size. */
    private void nudge(int key) {
        Design.Piece piece = piece();
        int across = key == GLFW.GLFW_KEY_RIGHT ? 1 : key == GLFW.GLFW_KEY_LEFT ? -1 : 0, up = key == GLFW.GLFW_KEY_UP ? 1 : key == GLFW.GLFW_KEY_DOWN ? -1 : 0;
        save();
        if (hasShiftDown()) {
            piece.angle = Math.floorMod(piece.angle + across, Design.ANGLES);
            piece.grow(up);
        } else {
            piece.x = Math.max(0, Math.min(Design.PLACES, piece.x + across));
            piece.y = Math.max(0, Math.min(Design.PLACES, piece.y - up));
        }
        number++;
    }

    // ------------------------------------------------------------------ drawing

    private static void shape(GuiGraphics g, int shape, int x, int y, int side, int rgb) {
        g.setColor((rgb >> 16 & 255) / 255f, (rgb >> 8 & 255) / 255f, (rgb & 255) / 255f, 1);
        RenderSystem.enableBlend();
        Motif motif = Shape.motif(shape);
        if (motif != null) g.blit(BodyTextures.motif(motif), x, y, 0, 0, side, side, side, side);
        else g.blit(BodyTextures.SHAPES, x, y, side, side, shape % Shape.GRID * Shape.CELL, shape / Shape.GRID * Shape.CELL, Shape.CELL, Shape.CELL,
                Shape.GRID * Shape.CELL, Shape.GRID * Shape.CELL);
        g.setColor(1, 1, 1, 1);
    }

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Tattoo creator"));
        int x = boardX(), y = boardY();
        g.fill(x - 1, y - 1, x + BOARD + 1, y + BOARD + 1, Ui.ORANGE);
        g.fill(x, y, x + BOARD, y + BOARD, 0xFF2A2732);
        g.enableScissor(x, y, x + BOARD, y + BOARD);
        int sx = (int) Math.round(screenX(0)), sy = (int) Math.round(screenY(0)), side = (int) Math.round(BOARD * zoom);
        g.fill(sx - 1, sy - 1, sx + side + 1, sy + side + 1, 0xFF000000);
        g.fill(sx, sy, sx + side, sy + side, BodyScreen.SKIN);
        // The middle, which is the axis of the repeated shapes.
        g.fill(sx + side / 2, sy, sx + side / 2 + 1, sy + side, 0x18000000);
        g.fill(sx, sy + side / 2, sx + side, sy + side / 2 + 1, 0x18000000);
        ResourceLocation image = BodyTextures.flat("board", design, number, 256);
        if (image != null) {
            RenderSystem.enableBlend();
            g.blit(image, sx, sy, 0, 0, side, side, side, side);
        }
        if (piece() != null) outline(g, piece());
        g.disableScissor();
        if (!usual()) {
            // Above the handles of the shape.
            g.pose().pushPose();
            g.pose().translate(0, 0, 100);
            g.fill(x + BOARD - CENTER, y, x + BOARD, y + 12, onCenter(mouseX, mouseY) ? Ui.ORANGE : 0xE017151D);
            Ui.center(g, L.t("Center"), x + BOARD - CENTER / 2, y + 2, CENTER - 4, Ui.TEXT);
            g.pose().popPose();
        }
        if (design.pieces.isEmpty()) {
            g.fill(x + 1, y + BOARD / 2 - 9, x + BOARD - 1, y + BOARD / 2 + 9, 0xD017151D);
            Ui.center(g, L.t("Choose a shape on the right"), x + BOARD / 2, y + BOARD / 2 - 4, BOARD - 12, Ui.TEXT);
        }
        String text = said != null ? said : piece() != null ? L.t("Orange corner: size and angle. Arrows: small steps, Shift: turn and resize.") : design.pieces.isEmpty()
                ? L.t("Or try Surprise!") : L.t("Wheel: zoom. Drag next to the shapes: move the view. Right click: remove.");
        Ui.fitTwo(g, text, x, y + BOARD + 4, BOARD, said != null ? Ui.ORANGE_LIGHT : Ui.LABEL);
        grid(g, mouseX, mouseY);
    }

    private void grid(GuiGraphics g, int mouseX, int mouseY) {
        int over = cellAt(mouseX, mouseY), x = right();
        for (int i = 0; i < LINES * COLUMNS && i + scroll * COLUMNS < count(); i++) {
            int shape = shape(i + scroll * COLUMNS), cx = x + i % COLUMNS * CELL, cy = gridY() + i / COLUMNS * CELL;
            g.fill(cx, cy, cx + CELL - 1, cy + CELL - 1, shape == over ? Ui.ORANGE : 0xFF2A2732);
            g.fill(cx + 1, cy + 1, cx + CELL - 2, cy + CELL - 2, BodyScreen.SKIN);
            shape(g, shape, cx + 2, cy + 2, CELL - 5, 0x1C1A20);
        }
        Ui.scrollbar(g, x + COLUMNS * CELL + 1, gridY(), LINES * CELL, scroll * CELL, Math.max(0, (count() + COLUMNS - 1) / COLUMNS - LINES) * CELL);
        for (int i = 0; i <= MIX; i++) {
            int ix = x + i * INK, iy = inkY();
            g.fill(ix, iy, ix + INK, iy + INK, i == Math.min(MIX, color) ? Ui.ORANGE : 0xFF000000);
            if (i < Design.ERASER) g.fill(ix + 1, iy + 1, ix + INK - 1, iy + INK - 1, 0xFF000000 | BodyPaint.COLORS[i]);
            else if (i == MIX) Mixer.rainbow(g, ix + 1, iy + 1, INK - 2);
            else {
                // Skin crossed out: takes away what is under it.
                g.fill(ix + 1, iy + 1, ix + INK - 1, iy + INK - 1, BodyScreen.SKIN);
                for (int k = 0; k < INK - 2; k++) g.fill(ix + 1 + k, iy + INK - 2 - k, ix + 2 + k, iy + INK - 1 - k, 0xFFC62828);
            }
        }
        int ink = inkAt(mouseX, mouseY);
        String tip = over >= 0 ? BodyNames.shape(over) : ink == Design.ERASER ? L.t("Eraser: this shape makes a hole in those below.")
                : ink == MIX ? L.t("Any color, with sliders.") : null;
        if (tip != null) g.renderTooltip(Ui.font(), Ui.text(tip), mouseX, mouseY);
    }

    private void outline(GuiGraphics g, Design.Piece piece) {
        float w = (float) (piece.width() * BOARD * zoom / 2), h = (float) (piece.height() * BOARD * zoom / 2);
        g.pose().pushPose();
        g.pose().translate(screenX(piece.centerX()), screenY(piece.centerY()), 50);
        g.pose().mulPose(Axis.ZP.rotation((float) piece.turn()));
        int x = Math.round(w), y = Math.round(h);
        g.fill(-x, -y, x, -y + 1, Ui.ORANGE);
        g.fill(-x, y - 1, x, y, Ui.ORANGE);
        g.fill(-x, -y, -x + 1, y, Ui.ORANGE);
        g.fill(x - 1, -y, x, y, Ui.ORANGE);
        grip(g, x, 0, 2, Ui.TEXT);
        grip(g, 0, y, 2, Ui.TEXT);
        grip(g, x, y, 3, Ui.ORANGE);
        g.pose().popPose();
    }

    static void grip(GuiGraphics g, int x, int y, int r, int color) {
        g.fill(x - r - 1, y - r - 1, x + r + 1, y + r + 1, 0xFF000000);
        g.fill(x - r, y - r, x + r, y + r, color);
    }
}

package fr.zenkaismputilities.body;

import fr.zenkaismputilities.body.Lock.Field;
import fr.zenkaismputilities.core.L;
import fr.zenkaismputilities.ui.Sfx;
import fr.zenkaismputilities.ui.Ui;
import fr.zenkaismputilities.ui.ZScreen;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;

/** Beard and moustache made by the player: the locks are taken on the face and moved with the mouse. */
final class BeardScreen extends ZScreen {
    private static final int W = 384, H = 236, FACE = 210, FREE = -1, TURNING = 3, UNDO = 40;
    /** Distance in pixels at which a lock can be taken. */
    private static final double NEAR = 7;

    private final Screen parent;
    private final Consumer<Boolean> done;
    private final BodyLook look;
    private List<Lock> locks;
    private final Deque<List<Lock>> before = new ArrayDeque<>();
    private final HeadView view = new HeadView();
    private int left, top, picked = -1, half = 1, held = FREE, beard, moustache;
    private boolean moved;

    /** look: with the beard to start from when the player made none. done: whether there is a beard to wear. */
    BeardScreen(Screen parent, BodyLook look, Consumer<Boolean> done) {
        super(L.t("Beard creator"));
        this.parent = parent;
        this.done = done;
        this.look = look.copy();
        beard = look.beard > Beard.STUBBLE && look.beard < Beard.BEARDS ? look.beard : 0;
        moustache = look.moustache;
        locks = new ArrayList<>(Bodies.beard());
        // A moustache chosen in the list becomes locks like the others.
        if (look.beard != Beard.OWN && (beard > 0 || moustache > 0)) locks = Beard.locks(beard, moustache);
        else if (moustache > 0) for (Lock lock : Beard.locks(0, moustache)) if (locks.size() < Lock.MOST) locks.add(lock);
        if (locks.isEmpty()) locks = Beard.locks(beard = 2, moustache = 1);
        this.look.beard = Beard.OWN;
        this.look.moustache = 0;
        view.zoom = 0.85;
        view.high = 0.38;
    }

    private int panel() {
        return left + 10 + FACE + 8;
    }

    private Lock lock() {
        return picked >= 0 && picked < locks.size() ? locks.get(picked) : null;
    }

    // ------------------------------------------------------------------ changes

    private void save() {
        before.push(new ArrayList<>(locks));
        if (before.size() > UNDO) before.removeLast();
    }

    /** The list of locks is never changed in place: each one is replaced by another. */
    private void show() {
        Bodies.tried(locks);
        BodyDraw.picked = picked;
    }

    private void change(Runnable what) {
        save();
        what.run();
        show();
        rebuildWidgets();
    }

    private void undo() {
        if (before.isEmpty()) return;
        locks = before.pop();
        if (lock() == null) picked = -1;
        show();
        rebuildWidgets();
    }

    private void replace(Field field, double value) {
        if (lock() == null) return;
        locks.set(picked, lock().copy().set(field, value));
        show();
    }

    private void add(Lock lock) {
        if (locks.size() < Lock.MOST) change(() -> {
            locks.add(lock);
            picked = locks.size() - 1;
            half = 1;
        });
    }

    private void remove() {
        if (lock() != null) change(() -> {
            locks.remove(picked);
            picked = -1;
        });
    }

    private void start() {
        change(() -> {
            locks = Beard.locks(beard, moustache);
            picked = -1;
        });
    }

    // ------------------------------------------------------------------ widgets

    @Override
    protected void init() {
        left = (width - W) / 2;
        top = Math.max(2, (height - H) / 2);
        Bodies.show(look);
        BodyDraw.stiff = true;
        show();
        int x = panel(), w = left + W - 12 - x, half = (w - 2) / 2, y = top + 28;
        addRenderableWidget(new Ui.Btn(x, y, w, L.t("Start from"), beard == 0 ? L.t("No beard") : BodyNames.beard(beard), () -> {
            beard = beard == 0 ? 2 : (beard + 1) % Beard.BEARDS;
            start();
        }).tip(L.t("Takes the locks of a ready-made beard. Undo brings yours back.")));
        addRenderableWidget(new Ui.Btn(x, y += 18, w, L.t("With"), BodyNames.moustache(moustache), () -> {
            moustache = (moustache + 1) % Beard.MOUSTACHES;
            start();
        }).tip(L.t("Takes the locks of a ready-made moustache. Undo brings yours back.")));
        addRenderableWidget(new Ui.Btn(x, y += 24, w, L.t("Add a lock"), locks.size() + "/" + Lock.MOST, () -> add(new Lock().set(Field.X, 1)
                .set(Field.Y, 1.2).set(Field.Z, -4.1).set(Field.SIDE, 0).set(Field.OUT, 8).set(Field.TURN, 0).set(Field.CURL, 0).set(Field.WIDE, 1.4)
                .set(Field.DEEP, 1).set(Field.TALL, 3).set(Field.END, 0.5).set(Field.BOTH, 1))));
        Lock lock = lock();
        if (lock != null) {
            addRenderableWidget(new Ui.Btn(x, y += 18, half, L.t("Same one again"), "", () -> {
                Lock twin = lock.copy();
                twin.place(Math.abs(twin.around()) < 7 ? twin.around() + 0.8 : twin.around() - 0.8, twin.away());
                add(twin);
            }));
            addRenderableWidget(new Ui.Btn(x + half + 2, y, half, L.t("Remove"), "", this::remove));
            addRenderableWidget(new Ui.Toggle(x, y += 18, w, L.t("Both sides"), lock.both(), () -> change(() -> {
                this.half = 1;
                replace(Field.BOTH, lock.both() ? 0 : 1);
            })));
            slider(x, y += 18, w, L.t("Lock width"), lock, Field.WIDE);
            slider(x, y += 18, w, L.t("Thickness"), lock, Field.DEEP);
            slider(x, y + 18, w, L.t("End"), lock, Field.END);
        }
        addRenderableWidget(new Ui.Btn(x, top + H - 40, half, L.t("Front"), "", () -> view.turn = 0));
        addRenderableWidget(new Ui.Btn(x + half + 2, top + H - 40, half, L.t("Side"), "", () -> view.turn = view.turn == 80 ? -80 : 80));
        addRenderableWidget(new Ui.Btn(x, top + H - 22, half, L.t("Undo"), "", this::undo));
        addRenderableWidget(new Ui.Btn(x + half + 2, top + H - 22, half, L.t("Wear it"), "", this::onClose).lit(true));
    }

    private void slider(int x, int y, int w, String label, Lock lock, Field field) {
        addRenderableWidget(new Ui.Slider(x, y, w, label, lock.get(field), field.zero, field.zero + field.most() * field.step, v -> {
            // One step back for the whole move of the slider.
            if (!moved) save();
            moved = true;
            replace(field, v);
        }, v -> Ui.percent((v - field.zero) / field.step / field.most())));
    }

    /** Kept whatever closes the page. */
    @Override
    public void removed() {
        Bodies.grow(locks);
        done.accept(!locks.isEmpty());
        Bodies.tried(null);
        Bodies.show(null);
        BodyDraw.picked = -1;
        BodyDraw.stiff = false;
        super.removed();
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    // ------------------------------------------------------------------ mouse

    private boolean onFace(double mx, double my) {
        return mx >= left + 10 && mx < left + 10 + FACE && my >= top + 28 && my < top + H - 24;
    }

    /** Takes the lock whose line passes closest to the mouse, on the sides of the head that can be seen. */
    private boolean take(double mx, double my) {
        double least = NEAR * NEAR;
        int found = -1, side = 1;
        for (int i = 0; i < locks.size(); i++) for (int half = 1; half >= (locks.get(i).both() ? -1 : 1); half -= 2) {
            if (!LockDrag.visible(view::see, locks.get(i).around() * half)) continue;
            double[][] path = Beard.path(locks.get(i), half, look.length);
            for (int k = 0; k + 1 < path.length; k++) {
                double[] a = LockDrag.see(view::see, path[k]), b = LockDrag.see(view::see, path[k + 1]);
                double dx = b[0] - a[0], dy = b[1] - a[1], t = Math.max(0, Math.min(1, ((mx - a[0]) * dx + (my - a[1]) * dy) / Math.max(1e-6, dx * dx + dy * dy)));
                double off = Math.pow(a[0] + dx * t - mx, 2) + Math.pow(a[1] + dy * t - my, 2);
                if (off >= least) continue;
                least = off;
                found = i;
                side = half;
            }
        }
        picked = found;
        half = side;
        return found >= 0;
    }

    private int handleAt(double mx, double my) {
        if (lock() == null) return FREE;
        double least = NEAR * NEAR;
        int found = FREE, side = half;
        for (int half = 1; half >= (lock().both() ? -1 : 1); half -= 2) for (int handle = 0; handle < 3; handle++) {
            if (!LockDrag.visible(view::see, lock().around() * half)) continue;
            double[] at = LockDrag.see(view::see, LockDrag.point(lock(), half, look.length, handle));
            double off = (at[0] - mx) * (at[0] - mx) + (at[1] - my) * (at[1] - my);
            if (off >= least) continue;
            least = off;
            found = handle;
            side = half;
        }
        half = side;
        return found;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        moved = false;
        if (super.mouseClicked(mx, my, button)) return true;
        setFocused(null);
        if (!onFace(mx, my) || !view.seen()) return false;
        held = button == 0 ? handleAt(mx, my) : FREE;
        if (held != FREE) return true;
        int last = picked;
        boolean taken = take(mx, my);
        if (button != 0) {
            remove();
            return true;
        }
        if (!taken) held = TURNING;
        else Sfx.click();
        if (picked != last) {
            show();
            rebuildWidgets();
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mx, double my, int button, double dx, double dy) {
        if (held == TURNING) {
            view.turn -= (float) dx * 1.5f;
            return true;
        }
        if (held == FREE || lock() == null) return super.mouseDragged(mx, my, button, dx, dy);
        if (!moved) save();
        moved = true;
        locks.set(picked, LockDrag.drag(lock(), half, look.length, held, view::see, mx, my));
        show();
        return true;
    }

    @Override
    public boolean mouseReleased(double mx, double my, int button) {
        held = FREE;
        moved = false;
        return super.mouseReleased(mx, my, button);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double dx, double dy) {
        if (onFace(mx, my)) view.zoom = Math.max(0.5, Math.min(1.8, view.zoom + Math.signum(dy) * 0.15));
        return true;
    }

    @Override
    public boolean keyPressed(int key, int scan, int modifiers) {
        if (hasControlDown() && "z".equalsIgnoreCase(GLFW.glfwGetKeyName(key, scan))) undo();
        else if (key == GLFW.GLFW_KEY_DELETE || key == GLFW.GLFW_KEY_BACKSPACE) remove();
        else return super.keyPressed(key, scan, modifiers);
        return true;
    }

    // ------------------------------------------------------------------ drawing

    @Override
    public void renderBackground(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        backdrop(g);
        Ui.frame(g, left, top, W, H);
        Ui.banner(g, width / 2, top + 7, W - 40, L.t("Beard creator"));
        int x = left + 10, y = top + 28, h = H - 52;
        view.draw(g, x, y, FACE, h, partialTick);
        if (view.seen()) {
            g.enableScissor(x, y, x + FACE, y + h);
            g.pose().pushPose();
            g.pose().translate(0, 0, 900);
            handles(g);
            g.pose().popPose();
            g.disableScissor();
        }
        Ui.center(g, lock() == null ? L.t("Click a lock. Beside it: turns the head.") : L.t("White: moves. Blue: bends. Orange: length and way."),
                x + FACE / 2, top + H - 19, FACE, Ui.LABEL);
    }

    private void handles(GuiGraphics g) {
        for (int i = 0; i < locks.size(); i++) for (int half = 1; half >= (locks.get(i).both() ? -1 : 1); half -= 2) {
            Lock lock = locks.get(i);
            if (i == picked || !LockDrag.visible(view::see, lock.around() * half)) continue;
            double[] root = LockDrag.see(view::see, LockDrag.point(lock, half, look.length, LockDrag.ROOT));
            int x = (int) Math.round(root[0]), y = (int) Math.round(root[1]);
            g.fill(x - 1, y - 1, x + 1, y + 1, 0x90FFFFFF);
        }
        if (lock() == null) return;
        int[] colors = {Ui.TEXT, 0xFF4FB8FF, Ui.ORANGE};
        for (int half = 1; half >= (lock().both() ? -1 : 1); half -= 2) for (int handle = 0; handle < 3; handle++) {
            if (!LockDrag.visible(view::see, lock().around() * half)) continue;
            double[] at = LockDrag.see(view::see, LockDrag.point(lock(), half, look.length, handle));
            CreatorScreen.grip(g, (int) Math.round(at[0]), (int) Math.round(at[1]), 2, colors[handle]);
        }
    }
}

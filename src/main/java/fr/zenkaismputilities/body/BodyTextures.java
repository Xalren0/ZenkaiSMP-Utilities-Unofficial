package fr.zenkaismputilities.body;

import com.mojang.blaze3d.platform.NativeImage;
import fr.zenkaismputilities.ZenkaiSMPUtilities;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;

/** Images of the tattoos, one per player and per body, painted by another thread: the previous one stays until the new one is ready. */
final class BodyTextures {
    private BodyTextures() {}

    /** One megabyte each on the graphics card: those of the players seen last. */
    private static final int MOST = 64;

    private static final class Sheet {
        private BodyLook look;
        private Object designs;
        private boolean working, ready;
        private int size, number;
        private final ResourceLocation id;
        private final DynamicTexture texture = new DynamicTexture(1, 1, true);

        Sheet(String name) {
            id = new ResourceLocation(ZenkaiSMPUtilities.ID, "body/" + name);
            Minecraft.getInstance().getTextureManager().register(id, texture);
        }

        /** Painted elsewhere, then given to the graphics card here. */
        void paint(Supplier<int[]> painter) {
            working = true;
            Util.backgroundExecutor().execute(() -> {
                NativeImage image = null;
                try {
                    image = image(painter.get());
                } catch (RuntimeException e) {
                    ZenkaiSMPUtilities.LOGGER.warn("Tattoos not painted", e);
                }
                NativeImage done = image;
                Minecraft.getInstance().execute(() -> take(done));
            });
        }

        private void take(NativeImage image) {
            working = false;
            if (image == null) return;
            if (image.getWidth() != size) com.mojang.blaze3d.platform.TextureUtil.prepareImage(texture.getId(), image.getWidth(), image.getHeight());
            size = image.getWidth();
            texture.setPixels(image);
            texture.upload();
            ready = true;
        }
    }

    /** The same player can have two bodies in one image: in a menu and in the world, or for the first person arm. With a single sheet, each
     *  one painted it again for itself, and the tattoos flickered. */
    private record Key(UUID player, boolean slim, Layout layout) {}

    private static int made;
    private static final Map<Key, Sheet> SHEETS = new LinkedHashMap<>(32, 0.75f, true);
    /** One per length and per layout. */
    private static final Map<String, Sheet> STUBBLE = new HashMap<>();
    private static final Map<Motif, BodyPaint.Mask> MASKS = new ConcurrentHashMap<>();

    private static NativeImage image(int[] argb) {
        int side = (int) Math.round(Math.sqrt(argb.length));
        NativeImage image = new NativeImage(side, side, false);
        for (int y = 0, i = 0; y < side; y++) for (int x = 0; x < side; x++, i++) {
            int p = argb[i];
            image.setPixelRGBA(x, y, p & 0xFF00FF00 | (p & 255) << 16 | p >> 16 & 255);
        }
        return image;
    }

    /** Null as long as nothing is painted. id: the real player. */
    static ResourceLocation sheet(UUID id, BodyLook look, Map<Integer, Design> designs, boolean slim, Layout layout) {
        Key key = new Key(id, slim, layout);
        Sheet sheet = SHEETS.get(key);
        if (sheet == null) {
            SHEETS.put(key, sheet = new Sheet("sheet_" + made++));
            Iterator<Sheet> oldest = SHEETS.values().iterator();
            while (SHEETS.size() > MOST && oldest.hasNext()) {
                Sheet old = oldest.next();
                if (old.working || old == sheet) continue;
                oldest.remove();
                Minecraft.getInstance().getTextureManager().release(old.id);
            }
        }
        if (!sheet.working && (sheet.look != look || sheet.designs != designs)) {
            sheet.look = look;
            sheet.designs = designs;
            BodyLook copy = look.copy();
            sheet.paint(() -> {
                int[] points = BodyPaint.sheet(copy, slim, layer -> {
                    if (!Design.is(layer.motif)) return layer.motif == Motif.DRAWING.ordinal() ? null : mask(Motif.of(layer.motif));
                    Design own = designs.get(layer.motif - Design.FIRST);
                    return own == null ? null : BodyPaint.mask(own, BodyTextures::shape);
                });
                return layout == null ? points : layout.move(points);
            });
        }
        return sheet.ready ? sheet.id : null;
    }

    static ResourceLocation stubble(int length, Layout layout) {
        String name = "stubble_" + length + (layout == null ? "" : "_" + Integer.toHexString(System.identityHashCode(layout)));
        Sheet sheet = STUBBLE.get(name);
        if (sheet == null) {
            STUBBLE.put(name, sheet = new Sheet(name));
            sheet.paint(() -> layout == null ? BodyPaint.stubble(length) : layout.move(BodyPaint.stubble(length)));
        }
        return sheet.ready ? sheet.id : null;
    }

    /** Designs shown flat, in the creator and in the list: by place. */
    private static final Map<String, Sheet> FLAT = new HashMap<>();

    /** design: a new object, or another number, when it changes. */
    static ResourceLocation flat(String place, Design design, int number, int side) {
        Sheet sheet = FLAT.computeIfAbsent(place, key -> new Sheet("flat_" + key));
        if (!sheet.working && (sheet.designs != design || sheet.number != number)) {
            sheet.designs = design;
            sheet.number = number;
            Design copy = design.copy();
            sheet.paint(() -> BodyPaint.design(copy, side, BodyTextures::shape));
        }
        return sheet.ready ? sheet.id : null;
    }

    static final ResourceLocation SHAPES = new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/body/shapes.png");
    private static volatile BodyPaint.Mask[] shapes;

    /** Any thread. */
    private static BodyPaint.Mask shape(int number) {
        if (number >= Shape.COUNT) return mask(Shape.motif(number));
        BodyPaint.Mask[] all = shapes;
        if (all == null) {
            BodyPaint.Mask image = read(SHAPES);
            all = new BodyPaint.Mask[Shape.COUNT];
            for (int i = 0; i < all.length; i++) {
                byte[] alpha = new byte[Shape.CELL * Shape.CELL], light = new byte[alpha.length];
                int x0 = i % Shape.GRID * Shape.CELL, y0 = i / Shape.GRID * Shape.CELL;
                if (image.w() >= x0 + Shape.CELL && image.h() >= y0 + Shape.CELL) for (int y = 0; y < Shape.CELL; y++) {
                    System.arraycopy(image.alpha(), (y0 + y) * image.w() + x0, alpha, y * Shape.CELL, Shape.CELL);
                    System.arraycopy(image.light(), (y0 + y) * image.w() + x0, light, y * Shape.CELL, Shape.CELL);
                }
                all[i] = new BodyPaint.Mask(Shape.CELL, Shape.CELL, alpha, light, null);
            }
            shapes = all;
        }
        return all[number];
    }

    static ResourceLocation motif(Motif motif) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/body/" + motif.file() + ".png");
    }

    private static BodyPaint.Mask mask(Motif motif) {
        return motif == null ? null : MASKS.computeIfAbsent(motif, key -> read(motif(key)));
    }

    private static BodyPaint.Mask read(ResourceLocation id) {
        try (InputStream in = Minecraft.getInstance().getResourceManager().open(id); NativeImage image = NativeImage.read(in)) {
            int w = image.getWidth(), h = image.getHeight();
            byte[] alpha = new byte[w * h], light = new byte[w * h];
            for (int i = 0; i < alpha.length; i++) {
                int p = image.getPixelRGBA(i % w, i / w);
                alpha[i] = (byte) (p >>> 24);
                light[i] = (byte) p;
            }
            return new BodyPaint.Mask(w, h, alpha, light, null);
        } catch (IOException e) {
            ZenkaiSMPUtilities.LOGGER.warn("Drawing missing: {}", id, e);
            return new BodyPaint.Mask(1, 1, new byte[1], new byte[1], null);
        }
    }
}

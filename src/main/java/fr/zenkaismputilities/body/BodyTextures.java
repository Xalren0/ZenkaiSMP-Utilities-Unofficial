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

/** Images of the tattoos, one per player, painted by another thread: the previous one stays until the new one is ready. */
final class BodyTextures {
    private BodyTextures() {}

    /** One megabyte each on the graphics card: those of the players seen last. */
    private static final int MOST = 48;

    private static final class Sheet {
        private BodyLook look;
        private byte[] drawing;
        private boolean slim, working, ready;
        private Layout layout;
        private int size;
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

    private static final Map<UUID, Sheet> SHEETS = new LinkedHashMap<>(32, 0.75f, true);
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
    static ResourceLocation sheet(UUID id, BodyLook look, byte[] drawing, boolean slim, Layout layout) {
        Sheet sheet = SHEETS.get(id);
        if (sheet == null) {
            SHEETS.put(id, sheet = new Sheet("sheet_" + id.toString().replace("-", "")));
            Iterator<Sheet> oldest = SHEETS.values().iterator();
            while (SHEETS.size() > MOST && oldest.hasNext()) {
                Sheet old = oldest.next();
                if (old.working || old == sheet) continue;
                oldest.remove();
                Minecraft.getInstance().getTextureManager().release(old.id);
            }
        }
        if (!sheet.working && (sheet.look != look || sheet.drawing != drawing || sheet.slim != slim || sheet.layout != layout)) {
            sheet.look = look;
            sheet.drawing = drawing;
            sheet.slim = slim;
            sheet.layout = layout;
            BodyLook copy = look.copy();
            sheet.paint(() -> {
                BodyPaint.Mask own = copy.draws() && !Drawing.empty(drawing) ? BodyPaint.drawing(drawing) : null;
                int[] points = BodyPaint.sheet(copy, slim, layer -> layer.motif == Motif.DRAWING.ordinal() ? own : mask(Motif.of(layer.motif)));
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

    static ResourceLocation motif(Motif motif) {
        return new ResourceLocation(ZenkaiSMPUtilities.ID, "textures/body/" + motif.file() + ".png");
    }

    private static BodyPaint.Mask mask(Motif motif) {
        return MASKS.computeIfAbsent(motif, key -> {
            try (InputStream in = Minecraft.getInstance().getResourceManager().open(motif(key)); NativeImage image = NativeImage.read(in)) {
                int w = image.getWidth(), h = image.getHeight();
                byte[] alpha = new byte[w * h], light = new byte[w * h];
                for (int i = 0; i < alpha.length; i++) {
                    int p = image.getPixelRGBA(i % w, i / w);
                    alpha[i] = (byte) (p >>> 24);
                    light[i] = (byte) p;
                }
                return new BodyPaint.Mask(w, h, alpha, light);
            } catch (IOException e) {
                ZenkaiSMPUtilities.LOGGER.warn("Drawing missing: {}", key, e);
                return new BodyPaint.Mask(1, 1, new byte[1], new byte[1]);
            }
        });
    }
}

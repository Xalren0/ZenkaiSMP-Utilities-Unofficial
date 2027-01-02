package fr.zenkaismputilities.render;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.ResourceLocation;

/**
 * Two aura defects, fixed in the text of their shaders.
 *
 * The flat DragonMineZ aura goes from one drawing to the next by mixing colours without taking transparency into account: where a spike
 * only exists in one of the two, its colour was mixed with black. Hence greyish spikes, above all with the red of the Kaioken.
 *
 * Divine, ascended divine, ritual and Blue auras (ZenkaiExtra) when several players have one: each point of the screen only received the
 * light of the closest body. Between two players, it therefore stopped abruptly, along a straight line: light veils cut with a knife, on
 * the ground and in the sky. Here, the three closest bodies are known, and their lights blend smoothly from one to another. A single
 * player keeps exactly the same picture. Only the known texts are changed, and the three together.
 */
public final class AuraBlend {
    private AuraBlend() {}

    private static final String SEED =
            "void main() { fragColor = texture(MaskSampler, uv).a > 0.5 ? vec4(uv, 1.0, 1.0) : vec4(-1.0, -1.0, 0.0, 0.0); }";
    private static final String JUMP = "        vec2 d = (c.xy - uv) * Dim;";
    private static final String START = "void main() {\n    time = Time;\n    vec4 nearest = texture(DistSampler, uv);";

    /** Each passage of the original shader, and ours. */
    private static final String[][] AURA = {
            {START, """
                    vec4 zmpuNear;
                    int zmpuSlot;
                    vec4 zmpuOut;

                    void zmpuOne() {
                        time = Time;
                        vec4 nearest = zmpuNear;"""},
            {"int slot = int(clamp(floor(texture(MaskSampler, nearest.xy).r * 255. / 16. + .5), 0., 7.));", "int slot = zmpuSlot;"},
            {"fragColor = vec4(mix(texture(SceneSampler, uv).rgb, luzCor(dc, pu * sY), fl), 1.);", "zmpuOut = vec4(luzCor(dc, pu * sY), fl);"},
            // Sparks stay close to the body: elsewhere, their computation always gave zero.
            {"    for (int j = 0; j < 42; j++) {", "    if (abs(p.x) < 19. && p.y > -4. && p.y < 52.) for (int j = 0; j < 42; j++) {"},
            {"    for (int j = 0; j < 8; j++) {\n        float id = float(j) + 50.",
            "    if (abs(p.x) < 12. && p.y > -20. && p.y < 72.) for (int j = 0; j < 8; j++) {\n        float id = float(j) + 50."},
            {"    fragColor = vec4(mix(scene, c, k), 1.);\n}", """
                        zmpuOut = vec4(c, k);
                    }

                    vec2 zmpuPlace(float cell) { return (vec2(mod(cell, 4096.),
                            floor(cell / 4096.)) + .5) / vec2(textureSize(DistSampler, 0)); }

                    vec4 zmpuAura(float cell, float slot) {
                        zmpuNear = cell < 0. ? vec4(-1., -1., 0., 0.) : vec4(zmpuPlace(cell), 1., 1.);
                        zmpuSlot = int(slot + .5);
                        zmpuOut = vec4(0.);
                        zmpuOne();
                        return zmpuOut;
                    }

                    void main() {
                        vec4 bodies = texture(DistSampler, uv);
                        vec3 slots = vec3(mod(bodies.w, 8.), mod(floor(bodies.w / 8.), 8.), floor(bodies.w / 64.));
                        vec3 back = texture(SceneSampler, uv).rgb;
                        if (bodies.y < 0. || Cena.x > .5 || texture(MaskSampler, uv).a >= .5) {
                            vec4 one = zmpuAura(bodies.x, slots.x);
                            if (one.a <= 0.) discard;
                            fragColor = vec4(mix(back, one.rgb, one.a), 1.);
                            return;
                        }
                        vec3 away = vec3(length((uv - zmpuPlace(bodies.x)) * ScreenSize), length((uv - zmpuPlace(bodies.y)) * ScreenSize),
                                bodies.z < 0. ? 1e9 : length((uv - zmpuPlace(bodies.z)) * ScreenSize)) + .004 * ScreenSize.y;
                        vec3 part = smoothstep(vec3(.5), vec3(1.), min(away.x, min(away.y, away.z)) / away);
                        vec3 light = vec3(0.);
                        float seen = 0.;
                        for (int i = 0; i < 3; i++) {
                            if (part[i] < .002) continue;
                            vec4 one = zmpuAura(bodies[i], slots[i]);
                            vec3 change = (one.rgb - back) * max(one.a, 0.);
                            // La flamme la plus visible compte plus : un voisin dont on ne voit presque rien ne la fait plus palir.
                            float weight = part[i] * (dot(change, change) + 1e-7);
                            light += change * weight;
                            seen += weight;
                        }
                        if (seen <= 0.) discard;
                        fragColor = vec4(back + light / seen, 1.);
                    }"""}};

    private static final String FLAT = "    vec4 finalColor = mix(currentFrameColor, nextFrameColor, fract(speed));";
    private static final String FLAT_TRUE = FLAT + """

                if (finalColor.a > 0.0)
                    finalColor.rgb = mix(currentFrameColor.rgb * currentFrameColor.a, nextFrameColor.rgb * nextFrameColor.a,
                    fract(speed)) / finalColor.a;""";

    /** Trials: keeps the original drawing of the divine auras. */
    private static boolean off;

    public static String smoother(String source) {
        if (source == null || AuraMesh.off()) return source;
        if (source.contains(FLAT)) return source.replace(FLAT, FLAT_TRUE);
        if (off || !source.contains(SEED) && !source.contains(JUMP) && !source.contains("vec4 nearest = texture(DistSampler, uv);"))
            return source;
        return smoother(source, text("ritual_aura_seed"), text("ritual_aura_jump"), text("ritual_aura"));
    }

    /** The villain auras (ZenkaiExtra) have almost the same texts, without our three bodies: only ours, to the character, are changed. */
    static String smoother(String source, String seed, String jump, String aura) {
        String plain = source.replace("\r", "");
        boolean ours = plain.equals(seed) || plain.equals(jump) || plain.equals(aura);
        return ours && knows(seed, jump, aura) ? change(source) : source;
    }

    /** Are these three texts the ones we know how to change? */
    static boolean knows(String seed, String jump, String aura) {
        if (seed == null || jump == null || aura == null || !seed.contains(SEED) || !jump.contains(JUMP)) return false;
        for (String[] part : AURA) if (aura.indexOf(part[0]) < 0 || aura.indexOf(part[0]) != aura.lastIndexOf(part[0])) return false;
        return aura.split("fragColor =", -1).length == 3;
    }

    static String change(String source) {
        if (source.contains(SEED)) return source.replace(SEED, SEED_MAIN);
        if (source.contains(JUMP)) return source.substring(0, source.indexOf("void main()")) + JUMP_MAIN;
        String text = source.replace("\r", "");
        if (!text.contains(START)) return source;
        text = text.replace("discard;", "{ zmpuOut = vec4(0.); return; }");
        for (String[] part : AURA) text = text.replace(part[0], part[1]);
        return text;
    }

    private static String text(String name) {
        try {
            var file = Minecraft.getInstance().getResourceManager().getResource(new ResourceLocation("zenkaismp",
                    "shaders/core/" + name + ".fsh"));
            if (file.isEmpty()) return null;
            try (InputStream in = file.get().open()) {
                return new String(in.readAllBytes(), StandardCharsets.UTF_8).replace("\r", "");
            }
        } catch (Exception e) {
            return null;
        }
    }

    /** A cell of the half-size image fits in one number: column + row x 4096. The places of the three bodies, then their numbers. */
    private static final String SEED_MAIN = """
            void main() {
                vec4 body = texture(MaskSampler, uv);
                fragColor = vec4(-1.0, -1.0, -1.0, 0.0);
                if (body.a > 0.5) {
                    vec2 cell = floor(gl_FragCoord.xy);
                    fragColor = vec4(cell.x + cell.y * 4096.0, -1.0, -1.0, clamp(floor(body.r * 255.0 / 16.0 + 0.5), 0.0, 7.0));
                }
            }
            """;

    private static final String JUMP_MAIN = """
            vec2 here;
            vec3 cells = vec3(-1.0);
            vec3 slots = vec3(-1.0);
            vec3 dists = vec3(1e30);

            // Keeps the three closest bodies, each one by its closest cell.
            void add(float cell, float slot) {
                if (cell < 0.0) return;
                vec2 d = vec2(mod(cell, 4096.0), floor(cell / 4096.0)) - here;
                float ds = dot(d, d);
                if (slot == slots.x) {
                    if (ds < dists.x) { cells.x = cell; dists.x = ds; }
                } else if (ds < dists.x) {
                    bool second = slot == slots.y;
                    cells = vec3(cell, cells.x, second ? cells.z : cells.y);
                    slots = vec3(slot, slots.x, second ? slots.z : slots.y);
                    dists = vec3(ds, dists.x, second ? dists.z : dists.y);
                } else if (slot == slots.y) {
                    if (ds < dists.y) { cells.y = cell; dists.y = ds; }
                } else if (ds < dists.y) {
                    cells = vec3(cells.x, cell, cells.y);
                    slots = vec3(slots.x, slot, slots.y);
                    dists = vec3(dists.x, ds, dists.y);
                } else if (ds < dists.z) {
                    cells.z = cell;
                    slots.z = slot;
                    dists.z = ds;
                }
            }

            void main() {
                here = floor(gl_FragCoord.xy);
                for (int y = -1; y <= 1; y++) for (int x = -1; x <= 1; x++) {
                    vec2 q = here + vec2(float(x), float(y)) * Jump;
                    if (q.x < 0.0 || q.y < 0.0 || q.x >= Dim.x || q.y >= Dim.y) continue;
                    vec4 c = texelFetch(InSampler, ivec2(q), 0);
                    add(c.x, mod(c.w, 8.0));
                    add(c.y, mod(floor(c.w / 8.0), 8.0));
                    add(c.z, floor(c.w / 64.0));
                }
                fragColor = vec4(cells, max(slots.x, 0.0) + 8.0 * max(slots.y, 0.0) + 64.0 * max(slots.z, 0.0));
            }
            """;

    /** Only for the comparison of the pictures with and without it. */
    static void off(boolean value) {
        off = value;
    }
}

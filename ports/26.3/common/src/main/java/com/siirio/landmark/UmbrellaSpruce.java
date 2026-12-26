package com.siirio.landmark;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * The very tall spruce of the tall spruce forest, as the approved draft builds it: flared foot, a bare log trunk
 * thinning to wall and fence, stair brackets and a wide shallow umbrella of needles that closes the sky.
 */
final class UmbrellaSpruce {
    /** Facing, step x, step z, the opposite facing. */
    private static final Object[][] SIDES = {{"north", 0, -1, "south"}, {"south", 0, 1, "north"},
            {"west", -1, 0, "east"}, {"east", 1, 0, "west"}};

    private UmbrellaSpruce() {
    }

    private record At(int x, int y, int z) {
    }

    /** One shape: block names by place, x and z from the trunk, y from the first air block. */
    static List<Map.Entry<int[], String>> shape(int variant) {
        Random r = new Random(0x5B9CEL * 31 + variant);
        Map<At, String> w = new LinkedHashMap<>();
        int h = 21 + variant % 4 * 2 + r.nextInt(3);
        for (int y = 0; y <= h; y++) {
            w.put(new At(0, y, 0), y < h - 5 ? "spruce_wood" : y < h - 1 ? "spruce_wood_wall[up=true]" : "spruce_wood_fence[]");
        }
        for (Object[] side : SIDES) {
            int dx = (int) side[1], dz = (int) side[2];
            String out = (String) side[0], in = (String) side[3];
            if (r.nextDouble() < .75) {
                if (r.nextDouble() < .3) {
                    w.put(new At(dx, 0, dz), "spruce_wood");
                    w.put(new At(dx, 1, dz), stair(in, "bottom"));
                    w.put(new At(2 * dx, 0, 2 * dz), "spruce_wood_slab[type=bottom]");
                } else {
                    w.put(new At(dx, 0, dz), stair(in, "bottom"));
                }
            }
            for (int y = 3; y < h - 11; y++) {
                if (r.nextDouble() < .045) {
                    w.putIfAbsent(new At(dx, y, dz), "spruce_wood_trapdoor[open=true,facing=" + out + "]");
                }
            }
            if (r.nextDouble() < .25) {
                w.put(new At(dx, h / 2 + r.nextInt(Math.max(1, h / 2 - 8)), dz), stair(in, "top"));
            }
        }
        int cap = h + 1;
        for (int i = 0; i < SIDES.length; i++) {
            Object[] side = SIDES[i];
            int dx = (int) side[1], dz = (int) side[2], y = cap - 5 + i % 2;
            String out = (String) side[0], in = (String) side[3];
            w.put(new At(dx, y, dz), stair(in, "top"));
            w.put(new At(dx, y + 1, dz), stair(out, "bottom"));
            w.put(new At(2 * dx, y + 1, 2 * dz), stair(in, "top"));
            w.put(new At(3 * dx, y + 2, 3 * dz), "spruce_wood_slab[type=bottom]");
        }
        // one trunk every 8x8 blocks at most, so the crown is broad enough to meet its neighbours
        double radius = 5.4 + r.nextDouble() * 1.3;
        long ragged = r.nextLong();
        for (int a = -8; a <= 8; a++) {
            for (int b = -8; b <= 8; b++) {
                double q = Math.hypot(a, b) / (radius * (.86 + .3 * Noise.noise(ragged, a / 2.4, b / 2.4)));
                if (q > 1) continue;
                int high = cap + (q < .34 ? 2 : q < .68 ? 1 : 0);
                for (int y = q > .83 ? cap - 1 : high - 1; y <= high; y++) w.putIfAbsent(new At(a, y, b), "L:spruce");
            }
        }
        List<Map.Entry<int[], String>> out = new ArrayList<>();
        w.forEach((at, block) -> out.add(Map.entry(new int[]{at.x(), at.y(), at.z()}, block)));
        out.sort((a, b) -> a.getKey()[1] - b.getKey()[1]);
        return out;
    }

    private static String stair(String facing, String half) {
        return "spruce_wood_stairs[facing=" + facing + ",half=" + half + ",shape=straight]";
    }
}

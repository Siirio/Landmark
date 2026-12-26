package com.siirio.landmark;

import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

/** A cluster of slanting striped rock blades with vines on their flanks and a little tree on the highest tips. */
final class Crags {
    private Crags() {
    }

    /** One blade: its axis from the foot, the flat cross-section's two directions, length and thickness. */
    private record Blade(double[] axis, double[] across, double[] up, double length, double radius) {
        /** How far x,y,z from the foot lie across and above the axis, or null outside the blade. */
        double[] at(int x, int y, int z) {
            double t = (x * axis[0] + y * axis[1] + z * axis[2]) / length;
            if (t < -.1 || t > 1) return null;
            double r = radius * Math.pow(1 - Math.max(0, t), .7) + .5;
            double a = x * across[0] + z * across[2], b = x * up[0] + y * up[1] + z * up[2];
            double wide = a / (r * 1.35), thick = b / (r * .75);
            return wide * wide + thick * thick <= 1 ? new double[]{a / r, b, t} : null;
        }
    }

    static final Trees.Species CRAG = (c, x, y, z) -> {
        Blade[] blades = new Blade[3];
        double turn = c.range(0, 6.283);
        for (int i = 0; i < blades.length; i++) {
            double a = turn + i * 2.09 + c.range(-.3, .3), rise = i == 0 ? c.range(.85, 1.05) : c.range(.5, .75);
            double cos = Math.cos(a), sin = Math.sin(a), flat = Math.cos(rise), high = Math.sin(rise);
            blades[i] = new Blade(new double[]{cos * flat, high, sin * flat}, new double[]{-sin, 0, cos},
                    new double[]{-cos * high, flat, -sin * high}, i == 0 ? c.range(20, 24) : c.range(15, 19),
                    i == 0 ? c.range(5.4, 6.4) : c.range(4, 5));
        }
        // the foot sits under the ground, so no blade starts in the air
        int foot = y - 1;
        for (int px = Math.max(c.minX, x - 26); px <= Math.min(c.minX + 15, x + 26); px++) {
            for (int pz = Math.max(c.minZ, z - 26); pz <= Math.min(c.minZ + 15, z + 26); pz++) {
                for (int py = foot - 2; py <= foot + 28; py++) {
                    BlockState rock = rock(c, blades, px - x, py - foot, pz - z, px, py, pz);
                    if (rock != null) c.log(px, py, pz, rock);
                    else if (py > foot + 3 && Noise.hash(c.seed ^ 0x71AEL, px * 31 + py, pz) < .025) {
                        hang(c, blades, x, foot, z, px, py, pz);
                    }
                }
            }
        }
        // drawn after the rock and only into air, from the two highest tips
        for (int i = 0; i < 2; i++) {
            Blade blade = blades[i];
            double reach = blade.length * .82;
            int tx = (int) Math.round(blade.axis[0] * reach), ty = (int) Math.round(blade.axis[1] * reach);
            int tz = (int) Math.round(blade.axis[2] * reach);
            int lean = i == 0 ? 2 : -2, height = 5 - i;
            BlockState wood = Blocks.ACACIA_LOG.defaultBlockState();
            c.line(x, foot, z, tx, ty, tz, tx + lean, ty + height, tz, wood);
            c.crown(x + tx + lean, foot + ty + height, z + tz, 3, 3.8 - i * .6, .2, c.foliage(Leaf.AUTUMN));
        }
    };

    private static BlockState rock(Canvas c, Blade[] blades, int x, int y, int z, int wx, int wy, int wz) {
        for (Blade blade : blades) {
            double[] in = blade.at(x, y, z);
            if (in == null) continue;
            double grain = Noise.hash(c.seed ^ 0x57L, wx * 31 + wy, wz);
            // an orange seam runs along the back of the blade, broken by a second narrow one
            double seam = in[0] + (Noise.noise(c.seed ^ 0x58L, (wx + wz) / 5.0, wy / 5.0) - .5) * .7;
            if (in[1] > 0 && (Math.abs(seam) < .48 || Math.abs(seam - .98) < .16)) {
                return (grain < .8 ? Blocks.ORANGE_TERRACOTTA : Blocks.TERRACOTTA).defaultBlockState();
            }
            if (in[2] > .75) return (grain < .6 ? Blocks.CALCITE : Blocks.DIORITE).defaultBlockState();
            return (grain < .6 ? Blocks.STONE : Blocks.ANDESITE).defaultBlockState();
        }
        return null;
    }

    /** A vine strand down the flank of a blade, where this open block has rock beside it. */
    private static void hang(Canvas c, Blade[] blades, int x, int foot, int z, int px, int py, int pz) {
        for (Direction face : Direction.Plane.HORIZONTAL) {
            int sx = px + face.getStepX(), sz = pz + face.getStepZ();
            if (rock(c, blades, sx - x, py - foot, sz - z, sx, py, sz) == null) continue;
            int length = 2 + (int) (Noise.hash(c.seed ^ 0x71AFL, px, pz * 31 + py) * 4);
            for (int k = 0; k < length; k++) {
                // a vine lives only under another vine, so the strand stops at the first block it cannot take
                if (rock(c, blades, px - x, py - k - foot, pz - z, px, py - k, pz) != null
                        || !c.vine(px, py - k, pz, face)) return;
            }
            return;
        }
    }
}

package com.siirio.landmark;

import java.util.List;

/** Whether the land suits a structure: judged over the whole footprint of its pieces, whatever mod they are from. */
public final class SiteCheck {
    /** A piece that is only given its height when it is placed, and then stands on the ground. */
    public static final int ON_GROUND = Integer.MIN_VALUE;
    /** How far a piece may be sunk on purpose: cellars and foundations. */
    private static final int CELLAR = 16;
    /** A piece this high above the ground is meant to hang in the air. */
    private static final int SKY = 24;
    private static final int SPACING = 8;

    /** The land a structure would stand on. */
    public interface Ground {
        /** First air above the ground. */
        int height(int x, int z);

        /** True where x,y,z belongs to a landmark. */
        boolean landmark(int x, int y, int z);
    }

    /** One rigid piece: its footprint, the height of its ground floor (or ON_GROUND) and its top. */
    public record Part(int minX, int minZ, int maxX, int maxZ, int base, int top) {
    }

    private SiteCheck() {
    }

    /**
     * False where a part would be buried, would hang over a drop or would reach into a landmark. The first part is
     * the one the structure starts with.
     *
     * @param surface   a structure of the surface; others may be wholly underground on purpose
     * @param tolerance how many blocks the land may stand above or below a part's floor
     */
    public static boolean fits(List<Part> parts, boolean surface, int tolerance, Ground ground) {
        for (int i = 0; i < parts.size(); i++) {
            if (!fits(parts.get(i), i == 0, surface, tolerance, ground)) return false;
        }
        return true;
    }

    private static boolean fits(Part part, boolean first, boolean surface, int tolerance, Ground ground) {
        boolean placedLater = part.base() == ON_GROUND;
        int centre = ground.height((part.minX() + part.maxX()) >> 1, (part.minZ() + part.maxZ()) >> 1);
        int base = placedLater ? centre : part.base();
        // wholly under the ground on purpose: a mine, a stronghold, a lower floor of a surface structure
        boolean underground = surface ? !first && !placedLater && part.top() < centre - 4 : base < centre - 12;
        int floor = Math.max(base, Math.min(centre, base + CELLAR));
        boolean sky = base > centre + SKY;
        for (int x = part.minX(); ; x = Math.min(part.maxX(), x + SPACING)) {
            for (int z = part.minZ(); ; z = Math.min(part.maxZ(), z + SPACING)) {
                // a part that only gets its height later stands on top of any landmark below this height
                if (ground.landmark(x, placedLater ? 200 : part.top(), z)) return false;
                if (!underground) {
                    int height = ground.height(x, z);
                    if (height - floor > tolerance) return false;
                    // water carries whatever stands at its level
                    if (base >= Terrain.SEA - 2) height = Math.max(height, Terrain.SEA);
                    if (!sky && floor - height > tolerance) return false;
                }
                if (z == part.maxZ()) break;
            }
            if (x == part.maxX()) break;
        }
        return true;
    }
}

package com.siirio.landmark;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.zip.InflaterInputStream;
import net.minecraft.core.BlockPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.feature.configurations.SpikeConfiguration;

/**
 * The End's middle, block for block as the approved preview draws it: the island's columns, the ten fading
 * towers and the exit portal with its roots and spiral tower. Written by design/end/export.py.
 */
public final class EndArena {
    private static final int HALF = 112, REACH = 16;

    private record Tower(int x, int z, BlockPos crystal, int reach, short[] at, byte[] level) {
    }

    private static final byte[][] COLUMNS = new byte[4 * HALF * HALF][];
    private static final Tower[] TOWERS = new Tower[10];
    private static final byte[] CENTRE;
    /** Where the dragon egg lies and the dragon perches, from the portal's origin. */
    public static final BlockPos EGG;
    /** The first free block above the ground at 0,0: the exit portal's origin. */
    public static final int BASE = 37;
    /** The first free block above the portal tower's stem, where the heightmap at 0,0 ends. */
    public static final int STEM_TOP;

    static {
        try (InputStream raw = EndArena.class.getResourceAsStream("/data/landmark/end_arena.bin");
             DataInputStream in = new DataInputStream(new InflaterInputStream(raw))) {
            for (int i = 0; i < COLUMNS.length; i++) {
                COLUMNS[i] = in.readNBytes(in.readUnsignedByte() * 5);
            }
            in.readUnsignedByte();
            for (int t = 0; t < TOWERS.length; t++) {
                int x = in.readShort(), z = in.readShort();
                BlockPos crystal = new BlockPos(in.readShort(), in.readShort(), in.readShort());
                int reach = in.readShort(), count = in.readInt();
                short[] at = new short[count * 3];
                byte[] level = new byte[count];
                for (int i = 0; i < count; i++) {
                    for (int a = 0; a < 3; a++) at[i * 3 + a] = in.readShort();
                    level[i] = in.readByte();
                }
                TOWERS[t] = new Tower(x, z, crystal, reach, at, level);
            }
            CENTRE = in.readNBytes(in.readInt() * 4);
            EGG = new BlockPos(in.readByte(), in.readByte(), in.readByte());
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        int top = 0;
        for (int i = 0; i < CENTRE.length; i += 4) {
            if (CENTRE[i] == 0 && CENTRE[i + 2] == 0) top = Math.max(top, CENTRE[i + 1] + 1);
        }
        STEM_TOP = BASE + top;
    }

    private EndArena() {
    }

    static void column(int x, int z, float[] occupancy, byte[] material) {
        if (x < -HALF || x >= HALF || z < -HALF || z >= HALF) return;
        byte[] runs = COLUMNS[(x + HALF) * 2 * HALF + z + HALF];
        for (int i = 0; i < runs.length; i += 5) {
            int from = (runs[i] & 255) << 8 | runs[i + 1] & 255, to = (runs[i + 2] & 255) << 8 | runs[i + 3] & 255;
            byte block = runs[i + 4] == 0 ? 0 : Landforms.block(runs[i + 4]);
            for (int y = from; y < to && y < occupancy.length; y++) {
                occupancy[y] = 1;
                material[y] = block;
            }
        }
    }

    /** The ten pillars of the dragon fight; a pillar's height is the block under its crystal. */
    static int[][] spikes() {
        int[][] spikes = new int[TOWERS.length][];
        for (int t = 0; t < TOWERS.length; t++) {
            Tower tower = TOWERS[t];
            spikes[t] = new int[] {tower.x, tower.z, REACH, tower.crystal.getY() - 1};
        }
        return spikes;
    }

    public static boolean placeTower(ServerLevelAccessor level, RandomSource random, SpikeConfiguration config,
                                     int x, int z) {
        for (Tower tower : TOWERS) {
            if (tower.x != x || tower.z != z) continue;
            BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
            for (int i = 0; i < tower.level.length; i++) {
                pos.set(tower.at[i * 3], tower.at[i * 3 + 1], tower.at[i * 3 + 2]);
                level.setBlock(pos, towerBlock(tower.level[i]), 2);
            }
            EndCrystal crystal = EntityType.END_CRYSTAL.create(level.getLevel());
            if (crystal != null) {
                crystal.setBeamTarget(config.getCrystalBeamTarget());
                crystal.setInvulnerable(config.isCrystalInvulnerable());
                BlockPos at = tower.crystal;
                crystal.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, random.nextFloat() * 360, 0);
                level.addFreshEntity(crystal);
            }
            return true;
        }
        return false;
    }

    private static BlockState towerBlock(int fade) {
        if (fade == 0) return Blocks.OBSIDIAN.defaultBlockState();
        if (fade == 6) return Blocks.BEDROCK.defaultBlockState();
        return EndBlocks.FADED[fade - 1].defaultBlockState();
    }

    public static void placePortal(ServerLevelAccessor level, BlockPos origin, boolean active) {
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < CENTRE.length; i += 4) {
            pos.setWithOffset(origin, CENTRE[i], CENTRE[i + 1], CENTRE[i + 2]);
            BlockState state = switch (CENTRE[i + 3]) {
                case 0 -> Blocks.BEDROCK.defaultBlockState();
                case 1 -> Blocks.OBSIDIAN.defaultBlockState();
                default -> active ? Blocks.END_PORTAL.defaultBlockState() : Blocks.AIR.defaultBlockState();
            };
            level.setBlock(pos, state, 3);
        }
    }
}

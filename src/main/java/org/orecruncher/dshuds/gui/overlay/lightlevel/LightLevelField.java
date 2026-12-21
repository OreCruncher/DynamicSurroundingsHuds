// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/gui/overlay/lightlevel/LightLevelField.java @ 9c13f29c0b

package org.orecruncher.dshuds.gui.overlay.lightlevel;

import java.util.function.Consumer;

import org.orecruncher.dshuds.lib.scanner.SectionWindow;

import net.minecraft.block.Block;
import net.minecraft.block.BlockSnow;
import net.minecraft.block.material.Material;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.EntityLiving;
import net.minecraft.init.Blocks;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.chunk.Chunk;
import net.minecraft.world.chunk.storage.ExtendedBlockStorage;

/**
 * The blocks around the player a monster could stand on, with their light, kept a section (16 cubed) at a time
 * ({@link SectionWindow}).
 * A section is looked at again only when something says it changed: a block in it or next to it (block updates),
 * its light, or its chunk loading. Moving only adds the sections coming into range. Light changes only re-read the
 * light of the blocks already found, which is cheap; anything else scans the section again, nearest first, a few
 * sections a tick, so a teleport or a large change is spread over a few ticks.
 * <p>
 * Everything here runs on the client thread: the scan reads blocks and asks the spawn rules, which mod blocks may
 * answer by looking at tile entities. Where a monster can stand is vanilla's ON_GROUND placement
 * (WorldEntitySpawner.canCreatureTypeSpawnAtLocation), as the 26.x line asks a zombie's.
 */
final class LightLevelField {

    /**
     * Full scans per tick. An empty section costs next to nothing; a full one up to 4096 block reads.
     */
    static final int SCANS_PER_TICK = 12;
    /**
     * Blocks above the player's feet that are looked at; the range applies below and around
     */
    static final int RANGE_UP = 3;
    // A world's sections, bottom to top (newer Minecraft's level asks its own)
    static final int MIN_SECTION_Y = 0;
    static final int MAX_SECTION_Y = 15;

    static final class Section extends SectionWindow.Section {
        final AxisAlignedBB bounds;
        int[] entries = new int[32];
        int count;
        boolean lightDirty;

        Section(int x, int y, int z) {
            super(x, y, z);
            this.bounds = new AxisAlignedBB(x << 4, y << 4, z << 4, (x + 1) << 4, (y + 1) << 4, (z + 1) << 4);
        }

        void add(int entry) {
            if (this.count == this.entries.length) {
                var grown = new int[this.entries.length * 2];
                System.arraycopy(this.entries, 0, grown, 0, this.count);
                this.entries = grown;
            }
            this.entries[this.count++] = entry;
        }
    }

    private final SectionWindow<Section> sections = new SectionWindow<>(Section::new);
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final BlockPos.MutableBlockPos below = new BlockPos.MutableBlockPos();

    private int scansLastTick;

    void clear() {
        this.sections.clear();
        this.scansLastTick = 0;
    }

    int sectionCount() {
        return this.sections.size();
    }

    int scansLastTick() {
        return this.scansLastTick;
    }

    void forEachSection(Consumer<Section> action) {
        for (var section : this.sections.sections())
            action.accept(section);
    }

    /**
     * A block changed: its section scans again, and those above and below it if it is at their edge (the block
     * under a spot decides whether something stands there; a monster needs the block over it clear)
     */
    void blockChanged(int x, int y, int z) {
        int sx = x >> 4;
        int sy = y >> 4;
        int sz = z >> 4;
        this.sections.markDirty(sx, sy, sz);
        if (((y + 1) >> 4) != sy)
            this.sections.markDirty(sx, sy + 1, sz);
        if (((y - 1) >> 4) != sy)
            this.sections.markDirty(sx, sy - 1, sz);
    }

    /**
     * Blocks in a box changed (1.12.2 says so for a chunk's arrival and for changes over many blocks): every
     * section it touches scans again, and those just above and below it
     */
    void blocksChanged(int x1, int y1, int z1, int x2, int y2, int z2) {
        int minY = Math.max(MIN_SECTION_Y, (y1 - 1) >> 4), maxY = Math.min(MAX_SECTION_Y, (y2 + 1) >> 4);
        for (int sx = x1 >> 4; sx <= x2 >> 4; sx++)
            for (int sz = z1 >> 4; sz <= z2 >> 4; sz++)
                for (int sy = minY; sy <= maxY; sy++)
                    this.sections.markDirty(sx, sy, sz);
    }

    /**
     * A section's light changed: its blocks read their light again
     */
    void lightChanged(int sx, int sy, int sz) {
        var section = this.sections.get(sx, sy, sz);
        if (section != null)
            section.lightDirty = true;
    }

    /**
     * A block's light changed: its section reads its light again, and the sections below and beside it where the
     * block is at their edge (a slab there takes its light from its neighbors)
     */
    void lightChangedAt(int x, int y, int z) {
        int sx = x >> 4, sy = y >> 4, sz = z >> 4;
        this.lightChanged(sx, sy, sz);
        if ((y - 1) >> 4 != sy)
            this.lightChanged(sx, (y - 1) >> 4, sz);
        if ((x - 1) >> 4 != sx)
            this.lightChanged((x - 1) >> 4, sy, sz);
        if ((x + 1) >> 4 != sx)
            this.lightChanged((x + 1) >> 4, sy, sz);
        if ((z - 1) >> 4 != sz)
            this.lightChanged(sx, sy, (z - 1) >> 4);
        if ((z + 1) >> 4 != sz)
            this.lightChanged(sx, sy, (z + 1) >> 4);
    }

    /**
     * A chunk arrived: every section of it in range scans again
     */
    void chunkChanged(int cx, int cz) {
        this.sections.markChunkDirty(cx, cz);
    }

    boolean isDirty(int sx, int sy, int sz) {
        return this.sections.isDirty(sx, sy, sz);
    }

    /**
     * Brings the sections in range up to date for a player at a block position: drops those now out of range,
     * adds those come into it, and scans the nearest of those that need it; those only the light changed in read it
     * again.
     */
    void update(World world, int px, int py, int pz, int range) {
        this.setRange(MIN_SECTION_Y, MAX_SECTION_Y, px, py, pz, range);
        for (var section : this.sections.sections())
            if (!section.dirty && section.lightDirty)
                this.refreshLight(world, section);
        this.scansLastTick = this.sections.scanNearest(SCANS_PER_TICK, px >> 4, py >> 4, pz >> 4, section -> this.scan(world, section));
    }

    /**
     * Sets the sections in range for a player at a block position: those out of it are dropped, new ones are added
     * to be scanned. Nothing changes while the player stays within the same sections.
     */
    void setRange(int levelMinY, int levelMaxY, int px, int py, int pz, int range) {
        int minY = Math.max(levelMinY, (py - range) >> 4), maxY = Math.min(levelMaxY, (py + RANGE_UP) >> 4);
        this.sections.setRange((px - range) >> 4, (px + range) >> 4, minY, maxY, (pz - range) >> 4, (pz + range) >> 4);
    }

    private void refreshLight(World world, Section section) {
        section.lightDirty = false;
        var chunk = loadedChunk(world, section.x, section.z);
        if (chunk == null)
            return;
        int baseX = section.x << 4, baseY = section.y << 4, baseZ = section.z << 4;
        for (int i = 0; i < section.count; i++) {
            int entry = section.entries[i];
            this.pos.setPos(baseX + LightLevels.localX(entry), baseY + LightLevels.localY(entry), baseZ + LightLevels.localZ(entry));
            var state = chunk.getBlockState(this.pos);
            section.entries[i] = LightLevels.withLight(entry, this.light(world, chunk, state, EnumSkyBlock.BLOCK),
                    this.light(world, chunk, state, EnumSkyBlock.SKY));
        }
    }

    private static Chunk loadedChunk(World world, int cx, int cz) {
        var chunk = world.getChunkProvider().getLoadedChunk(cx, cz);
        return chunk == null || chunk.isEmpty() ? null : chunk;
    }

    private static boolean isEmpty(ExtendedBlockStorage storage) {
        return storage == Chunk.NULL_BLOCK_STORAGE || storage.isEmpty();
    }

    private void scan(World world, Section section) {
        section.dirty = false;
        section.lightDirty = false;
        section.count = 0;

        // Not loaded yet: the chunk arriving marks it again
        var chunk = loadedChunk(world, section.x, section.z);
        if (chunk == null || section.y < MIN_SECTION_Y || section.y > MAX_SECTION_Y)
            return;
        var storage = chunk.getBlockStorageArray();
        ExtendedBlockStorage blocks = storage[section.y];
        ExtendedBlockStorage under = section.y > MIN_SECTION_Y ? storage[section.y - 1] : null;

        // Nothing to stand on in an empty section but the top of the one below it
        boolean underEmpty = under == null || isEmpty(under);
        boolean blocksEmpty = isEmpty(blocks);
        if (blocksEmpty && underEmpty)
            return;
        int layers = blocksEmpty ? 1 : 16;

        int baseX = section.x << 4, baseY = section.y << 4, baseZ = section.z << 4;
        var air = Blocks.AIR.getDefaultState();

        for (int ly = 0; ly < layers; ly++) {
            if (ly == 0 && underEmpty)
                continue;
            for (int lz = 0; lz < 16; lz++)
                for (int lx = 0; lx < 16; lx++) {
                    IBlockState belowState = ly > 0 ? blocks.get(lx, ly - 1, lz) : under.get(lx, 15, lz);
                    if (belowState.getMaterial() == Material.AIR)
                        continue;
                    IBlockState state = blocksEmpty ? air : blocks.get(lx, ly, lz);
                    // Most of a section underground
                    if (state.isFullCube())
                        continue;
                    this.pos.setPos(baseX + lx, baseY + ly, baseZ + lz);
                    this.below.setPos(baseX + lx, baseY + ly - 1, baseZ + lz);
                    float height = this.labelHeight(world, state, belowState);
                    if (Float.isNaN(height))
                        continue;
                    // A block in the spot with something to collide with (a slab, farmland, a path, a carpet, snow
                    // past one layer) keeps mobs out: vanilla's placement check passes it, but the mob, placed in it,
                    // collides (EntityLiving.isNotColliding). It read as a spawn spot, at the light below
                    boolean occupied = this.occupied(world, state);
                    // Its top is the floor of the spot above, labeled there at the same height: two labels, one over
                    // the other. The spot above's stays, its light the space's own
                    if (occupied && this.labeledAbove(world, state))
                        continue;
                    boolean spawnable = !occupied
                            && WorldEntitySpawner.canCreatureTypeSpawnAtLocation(EntityLiving.SpawnPlacementType.ON_GROUND, world, this.pos);
                    section.add(LightLevels.pack(lx, ly, lz, this.light(world, chunk, state, EnumSkyBlock.BLOCK),
                            this.light(world, chunk, state, EnumSkyBlock.SKY), spawnable, height));
                }
        }
    }

    // Whether a block in the spot has a collision box with height (a snow layer of one has none)
    private boolean occupied(World world, IBlockState state) {
        if (state.getMaterial() == Material.AIR)
            return false;
        var box = state.getCollisionBoundingBox(world, this.pos);
        return box != null && box != Block.NULL_AABB && box.maxY > 0;
    }

    // Whether the spot above an occupied one is labeled (as labelHeight finds it, with this block under it)
    private boolean labeledAbove(World world, IBlockState state) {
        if (this.pos.getY() >= 255 || state.getMaterial().isLiquid())
            return false;
        var above = this.pos.up();
        var aboveState = world.getBlockState(above);
        if (aboveState.isFullCube() || aboveState.getMaterial().isLiquid())
            return false;
        if (aboveState.getMaterial() == Material.AIR || aboveState.getBlock() == Blocks.SNOW_LAYER)
            return true;
        var box = aboveState.getCollisionBoundingBox(world, above);
        return box == null || box == Block.NULL_AABB || box.maxY < 1;
    }

    /**
     * The spot's light. Slabs, stairs, farmland and paths are opaque in 1.12.2 and store 0 in the chunk: theirs is the
     * brightest of the neighbors above and beside, as World.getLight reads it. Not for the other blocks the game reads
     * so (every block light passes through: plants, torches), which store their own: a torch's spot read 13 and the
     * plant beside it 14. The 26.x line reads its light engine, where they all carry their own.
     */
    private int light(World world, Chunk chunk, IBlockState state, EnumSkyBlock type) {
        if (!state.useNeighborBrightness() || state.getLightOpacity(world, this.pos) < 15)
            return chunk.getLightFor(type, this.pos);
        int light = 0;
        for (var facing : NEIGHBORS)
            light = Math.max(light, world.getLightFor(type, this.pos.offset(facing)));
        return light;
    }

    private static final EnumFacing[] NEIGHBORS = { EnumFacing.UP, EnumFacing.NORTH, EnumFacing.SOUTH, EnumFacing.WEST,
            EnumFacing.EAST };

    /**
     * Where the label goes over a spot, in blocks above its bottom: on whatever is under it (below 0 for a slab),
     * or on a thin block in it (carpet, snow). NaN where nothing can stand: in a fluid, in or on a full block's
     * worth of collision, on nothing.
     */
    private float labelHeight(World world, IBlockState state, IBlockState belowState) {
        if (state.getMaterial().isLiquid() || belowState.getMaterial().isLiquid())
            return Float.NaN;
        var belowBox = belowState.getCollisionBoundingBox(world, this.below);
        // A zero-height box (one layer of snow) is nothing to stand on: the snow's own spot is labeled
        if (belowBox == null || belowBox == Block.NULL_AABB || belowBox.maxY <= 0)
            return Float.NaN;
        // On snow, its top as drawn: its collision is a layer lower
        float height = belowState.getBlock() == Blocks.SNOW_LAYER
                ? belowState.getValue(BlockSnow.LAYERS) / 8F - 1F
                : (float) belowBox.maxY - 1F;

        if (state.getBlock() == Blocks.SNOW_LAYER) {
            // Thin snow has no collision, but the label should sit on it
            height = Math.max(height, state.getValue(BlockSnow.LAYERS) / 8F);
        } else if (state.getMaterial() != Material.AIR) {
            var box = state.getCollisionBoundingBox(world, this.pos);
            if (box != null && box != Block.NULL_AABB) {
                float top = (float) box.maxY;
                // Standing on it puts you in the block above, which is looked at in its turn
                if (top >= 1F)
                    return Float.NaN;
                height = Math.max(height, top);
            }
        }
        return height;
    }
}

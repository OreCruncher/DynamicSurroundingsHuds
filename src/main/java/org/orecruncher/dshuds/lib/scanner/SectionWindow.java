// SPDX-License-Identifier: MIT
// Copyright (c) OreCruncher - https://github.com/OreCruncher/DynamicSurroundingsHuds

// 26.x source: common/src/main/java/org/orecruncher/dsurround/lib/scanner/SectionWindow.java @ 9c13f29c0b

package org.orecruncher.dshuds.lib.scanner;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.function.Consumer;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;

/**
 * The sections (16 cubed) in a box around the player, each holding what its owner found in it, looked at again only
 * when marked dirty (a block in or near it changed, its light, its chunk loading) or new to the box, the nearest first
 * and a few a tick, so a teleport or a large change is spread over a few ticks. Moving only adds the sections coming
 * into range, and drops those that left it.
 * <p>
 * The light level overlay's. Client thread only. A section's key packs its coordinates as newer Minecraft's
 * SectionPos.asLong does (1.12.2 has none).
 *
 * @param <S> the owner's section, holding what it found
 */
public final class SectionWindow<S extends SectionWindow.Section> {

    /**
     * A section of the window: where it is, and whether it is to be looked at again. Owners add what they find in it.
     */
    public static class Section {
        public final long key;
        public final int x, y, z;
        public boolean dirty = true;

        protected Section(int x, int y, int z) {
            this.key = asLong(x, y, z);
            this.x = x;
            this.y = y;
            this.z = z;
        }
    }

    /**
     * Makes a section new to the window
     */
    @FunctionalInterface
    public interface Factory<S> {
        S make(int x, int y, int z);
    }

    private final Factory<S> factory;
    private final Long2ObjectOpenHashMap<S> sections = new Long2ObjectOpenHashMap<>();
    private final List<S> pending = new ArrayList<>();

    // The sections in range, inclusive; an empty range (min above max) until the first setRange
    private int minX = 1, maxX = 0, minY = 1, maxY = 0, minZ = 1, maxZ = 0;

    public SectionWindow(Factory<S> factory) {
        this.factory = factory;
    }

    /**
     * A section's coordinates as one long: x and z 22 bits each, y 20, as SectionPos.asLong
     */
    static long asLong(int x, int y, int z) {
        return ((long) x & 0x3FFFFFL) << 42 | ((long) y & 0xFFFFFL) | ((long) z & 0x3FFFFFL) << 20;
    }

    public void clear() {
        this.sections.clear();
        this.pending.clear();
        this.minX = this.minY = this.minZ = 1;
        this.maxX = this.maxY = this.maxZ = 0;
    }

    /**
     * Sets the sections in range, inclusive: those out of it are dropped, new ones are added, dirty. Nothing changes
     * while the range stays the same.
     *
     * @return whether the range changed
     */
    public boolean setRange(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        if (minX == this.minX && maxX == this.maxX && minY == this.minY && maxY == this.maxY && minZ == this.minZ && maxZ == this.maxZ)
            return false;

        this.minX = minX;
        this.maxX = maxX;
        this.minY = minY;
        this.maxY = maxY;
        this.minZ = minZ;
        this.maxZ = maxZ;

        this.sections.values().removeIf(s -> s.x < minX || s.x > maxX || s.y < minY || s.y > maxY || s.z < minZ || s.z > maxZ);
        for (int sx = minX; sx <= maxX; sx++)
            for (int sy = minY; sy <= maxY; sy++)
                for (int sz = minZ; sz <= maxZ; sz++) {
                    long key = asLong(sx, sy, sz);
                    if (!this.sections.containsKey(key))
                        this.sections.put(key, this.factory.make(sx, sy, sz));
                }
        return true;
    }

    /**
     * The section, if it is in the window
     */
    public S get(int sx, int sy, int sz) {
        return this.sections.get(asLong(sx, sy, sz));
    }

    public void markDirty(int sx, int sy, int sz) {
        var section = this.get(sx, sy, sz);
        if (section != null)
            section.dirty = true;
    }

    public boolean isDirty(int sx, int sy, int sz) {
        var section = this.get(sx, sy, sz);
        return section != null && section.dirty;
    }

    /**
     * A chunk arrived: every section of it in range is to be looked at again
     */
    public void markChunkDirty(int cx, int cz) {
        if (cx < this.minX || cx > this.maxX || cz < this.minZ || cz > this.maxZ)
            return;
        for (int sy = this.minY; sy <= this.maxY; sy++)
            this.markDirty(cx, sy, cz);
    }

    /**
     * Looks at up to {@code max} dirty sections, the nearest to the player's section first (they are only sorted when
     * there are more than that). {@code scan} is to clear the section's {@link Section#dirty}.
     *
     * @return how many were looked at
     */
    public int scanNearest(int max, int cx, int cy, int cz, Consumer<S> scan) {
        this.pending.clear();
        for (var section : this.sections.values())
            if (section.dirty)
                this.pending.add(section);
        if (this.pending.size() > max)
            this.pending.sort(Comparator.comparingInt(s -> distanceSq(s, cx, cy, cz)));
        int scans = Math.min(this.pending.size(), max);
        for (int i = 0; i < scans; i++)
            scan.accept(this.pending.get(i));
        this.pending.clear();
        return scans;
    }

    private static int distanceSq(Section s, int cx, int cy, int cz) {
        int dx = s.x - cx, dy = s.y - cy, dz = s.z - cz;
        return dx * dx + dy * dy + dz * dz;
    }

    /**
     * The sections in the window, in no order
     */
    public Collection<S> sections() {
        return this.sections.values();
    }

    public int size() {
        return this.sections.size();
    }
}

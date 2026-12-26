package io.github.halfmasa.xaerobinding.feature.voxy;

//#if MC == 26.3
import me.cortex.voxy.common.voxelization.VoxelizedSection;
import me.cortex.voxy.common.voxelization.WorldVoxilizedSectionMipper;
import me.cortex.voxy.common.world.WorldEngine;
import me.cortex.voxy.common.world.WorldUpdater;
import me.cortex.voxy.common.world.other.Mapper;
import net.minecraft.core.SectionPos;

import java.util.Arrays;
import java.util.TreeMap;

/** Holds only the worker's converted data, never the live LevelChunk or client world. */
public final class VoxySurfaceBatch
{
    public interface Job
    {
        int cx();
        int cy();
        int cz();
        WorldEngine world();
        VoxySurfaceBatch halfmasa$getBatch();
        void halfmasa$setBatch(VoxySurfaceBatch batch);
    }

    private static final ThreadLocal<VoxySurfaceFilter> FILTER = ThreadLocal.withInitial(VoxySurfaceFilter::new);
    private static final int VOLUME = VoxelizedSection.getBaseIndexForLevel(1);
    private final TreeMap<Integer, long[]> columns = new TreeMap<>();
    private final Object ticket;
    private int remaining, x, z;

    public VoxySurfaceBatch(int expected)
    {
        this.remaining = expected;
        this.ticket = expected > 0 ? new Object() : null;
    }

    public static boolean enabled(WorldEngine engine)
    {
        return engine.storage instanceof VoxyCompactStorage storage && storage.surfaceEnabled();
    }

    public void attach(Job task)
    {
        task.halfmasa$setBatch(this);
        VoxyCompactStorage storage = (VoxyCompactStorage) task.world().storage;
        storage.expectUpdate(SectionPos.asLong(task.cx(), task.cy(), task.cz()), this.ticket);
    }

    /** Voxy reuses the input on the next conversion. Copy only the full resolution samples. */
    public synchronized boolean collect(VoxelizedSection section)
    {
        this.x = section.x;
        this.z = section.z;
        this.columns.put(section.y, Arrays.copyOf(section.section, VOLUME));
        return this.remaining > 0 && --this.remaining == 0;
    }

    private static void rebuild(WorldEngine engine, VoxelizedSection section)
    {
        int occupied = 0;
        for (int i = 0; i < VOLUME; i++) occupied += Mapper.isNotAirInt(section.section[i]);
        section.lvl0NonAirCount = occupied;
        WorldVoxilizedSectionMipper.mipSection(section, engine.getMapper());
    }

    /** Invoked on the final worker before Voxy drops its engine reference. */
    public void commit(WorldEngine engine)
    {
        VoxyCompactStorage storage = (VoxyCompactStorage) engine.storage;
        VoxelizedSection result = VoxelizedSection.createEmpty();
        while (!this.columns.isEmpty())
        {
            int bottom = this.columns.firstKey();
            int count = 1;
            while (this.columns.containsKey(bottom + count)) count++;
            long[][] slices = new long[count][];
            for (int n = 0; n < count; n++) slices[n] = this.columns.remove(bottom + n);
            storage.filter(FILTER.get(), slices);
            for (int n = 0; n < count; n++)
            {
                result.setPosition(this.x, bottom + n, this.z);
                System.arraycopy(slices[n], 0, result.section, 0, VOLUME);
                rebuild(engine, result);
                if (this.ticket == null) WorldUpdater.insertUpdate(engine, result);
                else storage.publishUpdate(engine, result, this.ticket);
            }
        }
    }
}
//#endif

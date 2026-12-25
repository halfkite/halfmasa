package io.github.halfmasa.xaerobinding.feature.renderfilter;

import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Set;
import java.util.function.BiConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
//#if MC >= 26.1
import net.minecraft.util.LightCoordsUtil;
//#else
//$$ import net.minecraft.client.renderer.LightTexture;
//#endif
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LightBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.lighting.ChunkSkyLightSources;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;

/** A client-only vanilla light engine. Only the client tick mutates the engine or reads live chunks.
 * Mesh workers sample vanilla's published layer data, never the mutable chunk map. */
public final class FilteredLighting implements LightChunkGetter {
    private static volatile FilteredLighting current;
    private final ClientLevel level;
    private final RenderFilterRules.Snapshot<Block> rules;
    private final LevelLightEngine engine;
    private final Long2ObjectOpenHashMap<Column> columns = new Long2ObjectOpenHashMap<>();
    // Never sample the engine's fallback sky value for a column still in the queue.
    private volatile LongOpenHashSet ready = new LongOpenHashSet();
    private final ArrayDeque<ChunkPos> pending = new ArrayDeque<>();
    private final Set<SectionPos> dirty = new HashSet<>();
    private final boolean sky;
    private ChunkPos center;
    private int radius;
    private int rescan;
    private static final int COLUMNS_PER_TICK = 4;

    private FilteredLighting(ClientLevel level, RenderFilterRules.Snapshot<Block> rules) {
        this.level = level;
        this.rules = rules;
        sky = level.dimensionType().hasSkyLight();
        engine = new LevelLightEngine(this, true, sky);
    }

    static boolean tick(Minecraft mc, RenderFilterRules.Snapshot<Block> rules, boolean enabled) {
        var old = current;
        if (!enabled || !rules.active() || mc.level == null || mc.player == null) {
            current = null;
            return old != null;
        }
        var next = old;
        if (old == null || old.level != mc.level || old.rules != rules)
            next = new FilteredLighting(mc.level, rules);
        next.update(mc.player.chunkPosition(), mc.options.getEffectiveRenderDistance()+1);
        current = next;
        return old != next;
    }

    public static boolean active() { return current != null; }

    public static BlockState sampleState(BlockState state) {
        var lighting = current;
        return lighting == null ? state : lighting.filtered(state);
    }

    private BlockState filtered(BlockState state) {
        if (state.isAir() || !rules.hides(state.getBlock())) return state;
        int emission = state.getLightEmission();
        return emission == 0 ? Blocks.AIR.defaultBlockState()
                : Blocks.LIGHT.defaultBlockState().setValue(LightBlock.LEVEL, emission);
    }

    public static int sample(BlockPos pos, int original) {
        var lighting = current;
        //#if MC >= 26.1
        if (lighting == null || !lighting.ready.contains(ChunkPos.pack(pos.getX() >> 4, pos.getZ() >> 4)))
        //#else
        //$$ if (lighting == null || !lighting.ready.contains(ChunkPos.asLong(pos.getX() >> 4, pos.getZ() >> 4)))
        //#endif
            return original;
        var engine = lighting.engine;
        int block = engine.getLayerListener(LightLayer.BLOCK).getLightValue(pos);
        int sky = lighting.sky ? engine.getLayerListener(LightLayer.SKY).getLightValue(pos) : 0;
        //#if MC >= 26.1
        return LightCoordsUtil.max(original, LightCoordsUtil.pack(block, sky));
        //#else
        //$$ return LightTexture.pack(Math.max(block, LightTexture.block(original)), Math.max(sky, LightTexture.sky(original)));
        //#endif
    }

    @Override public BlockGetter getLevel() { return level; }
    //#if MC >= 26.1
    @Override public LightChunk getChunkForLighting(int x,int z) { return columns.get(ChunkPos.pack(x,z)); }
    //#else
    //$$ @Override public LightChunk getChunkForLighting(int x,int z) { return columns.get(ChunkPos.asLong(x,z)); }
    //#endif
    @Override public void onLightUpdate(LightLayer layer, SectionPos section) { dirty.add(section); }

    private void update(ChunkPos origin, int distance) {
        boolean removed = false;
        if (!origin.equals(center) || radius != distance || pending.isEmpty() && --rescan <= 0) {
            center = origin;
            radius = distance;
            rescan = 20;
            var iter = columns.values().iterator();
            while (iter.hasNext()) {
                var column = iter.next();
                var pos = column.chunk.getPos();
                //#if MC >= 26.1
                if (Math.abs(pos.x()-origin.x()) > radius || Math.abs(pos.z()-origin.z()) > radius ||
                //#else
                //$$ if (Math.abs(pos.x-origin.x) > radius || Math.abs(pos.z-origin.z) > radius ||
                //#endif
                        //#if MC >= 26.1
                        level.getChunkSource().getChunkNow(pos.x(),pos.z()) != column.chunk) {
                        //#else
                        //$$ level.getChunkSource().getChunkNow(pos.x,pos.z) != column.chunk) {
                        //#endif
                    iter.remove();
                    removed = true;
                    engine.setLightEnabled(pos,false);
                    for (int i=0; i<level.getSectionsCount(); i++)
                        engine.updateSectionStatus(SectionPos.of(pos,level.getSectionYFromSectionIndex(i)),true);
                }
            }
            pending.clear();
            for (int ring=0; ring<=radius; ring++) {
                for (int x=-ring; x<=ring; x++) {
                    //#if MC >= 26.1
                    enqueue(origin.x()+x,origin.z()-ring);
                    //#else
                    //$$ enqueue(origin.x+x,origin.z-ring);
                    //#endif
                    //#if MC >= 26.1
                    if (ring>0) enqueue(origin.x()+x,origin.z()+ring);
                    //#else
                    //$$ if (ring>0) enqueue(origin.x+x,origin.z+ring);
                    //#endif
                }
                for (int z=1-ring; z<ring; z++) {
                    //#if MC >= 26.1
                    enqueue(origin.x()-ring,origin.z()+z);
                    //#else
                    //$$ enqueue(origin.x-ring,origin.z+z);
                    //#endif
                    //#if MC >= 26.1
                    enqueue(origin.x()+ring,origin.z()+z);
                    //#else
                    //$$ enqueue(origin.x+ring,origin.z+z);
                    //#endif
                }
            }
        }
        if (removed) ready = new LongOpenHashSet(columns.keySet());
        int remaining = COLUMNS_PER_TICK;
        while (!pending.isEmpty() && remaining>0) {
            var pos = pending.removeFirst();
            //#if MC >= 26.1
            var chunk = level.getChunkSource().getChunkNow(pos.x(),pos.z());
            //#else
            //$$ var chunk = level.getChunkSource().getChunkNow(pos.x,pos.z);
            //#endif
            //#if MC >= 26.1
            if (chunk == null || columns.containsKey(pos.pack())) continue;
            //#else
            //$$ if (chunk == null || columns.containsKey(pos.toLong())) continue;
            //#endif
            remaining--;
            var column = new Column(chunk);
            //#if MC >= 26.1
            columns.put(pos.pack(),column);
            //#else
            //$$ columns.put(pos.toLong(),column);
            //#endif
            for (int i=0; i<chunk.getSectionsCount(); i++) {
                if (chunk.getSection(i).hasOnlyAir()) continue;
                var section = SectionPos.of(pos,chunk.getSectionYFromSectionIndex(i));
                engine.updateSectionStatus(section,false);
                dirty.add(section);
            }
            engine.propagateLightSources(pos);
        }
        if (engine.hasLightWork()) engine.runLightUpdates();
        if (remaining != COLUMNS_PER_TICK) ready = new LongOpenHashSet(columns.keySet());
        for (var section : dirty) {
            //#if MC >= 26.1
            if (columns.containsKey(ChunkPos.pack(section.x(),section.z())))
            //#else
            //$$ if (columns.containsKey(ChunkPos.asLong(section.x(),section.z())))
            //#endif
                level.getChunkSource().onLightUpdate(LightLayer.BLOCK,section);
        }
        dirty.clear();
    }

    private void enqueue(int x,int z) {
        //#if MC >= 26.1
        if (!columns.containsKey(ChunkPos.pack(x,z)) && level.getChunkSource().getChunkNow(x,z)!=null)
        //#else
        //$$ if (!columns.containsKey(ChunkPos.asLong(x,z)) && level.getChunkSource().getChunkNow(x,z)!=null)
        //#endif
            pending.addLast(new ChunkPos(x,z));
    }

    public static void changed(LevelChunk chunk, BlockPos pos) {
        var light = current;
        if (light == null || chunk.getLevel()!=light.level) return;
        //#if MC >= 26.1
        Column column = light.columns.get(chunk.getPos().pack());
        //#else
        //$$ Column column = light.columns.get(chunk.getPos().toLong());
        //#endif
        if (column == null || column.chunk != chunk) return;
        var section = SectionPos.of(pos);
        light.engine.updateSectionStatus(section,chunk.getSection(chunk.getSectionIndex(pos.getY())).hasOnlyAir());
        if (light.sky) column.sources.update(column,pos.getX() & 15,pos.getY(),pos.getZ() & 15);
        light.engine.checkBlock(pos);
    }

    private final class Column implements LightChunk {
        final LevelChunk chunk;
        final ChunkSkyLightSources sources;
        Column(LevelChunk chunk) {
            this.chunk = chunk;
            sources = new ChunkSkyLightSources(chunk);
            if (!sky) return;
            // Skip palettes with no visible occluders, then let vanilla test the actual faces.
            boolean[] found = new boolean[256];
            int remaining = 256;
            for (int i=chunk.getHighestFilledSectionIndex(); i>=0 && remaining>0; i--) {
                var section = chunk.getSection(i);
                if (section.hasOnlyAir() || !section.maybeHas(s -> !s.isAir() && !rules.hides(s.getBlock()))) continue;
                int base = chunk.getSectionYFromSectionIndex(i) << 4;
                for (int j=0;j<256;j++) {
                    if (found[j]) continue;
                    int x=j&15, z=j>>4;
                    for (int y=15;y>=0;y--) {
                        var state = section.getBlockState(x,y,z);
                        if (!state.isAir() && !rules.hides(state.getBlock()) && sources.update(this,x,base+y,z)) {
                            found[j]=true;
                            remaining--;
                            break;
                        }
                    }
                }
            }
        }
        //#if MC >= 1.21.3
        @Override public int getMinY() { return chunk.getMinY(); }
        //#else
        //$$ @Override public int getMinBuildHeight() { return chunk.getMinBuildHeight(); }
        //#endif
        @Override public int getHeight() { return chunk.getHeight(); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public BlockState getBlockState(BlockPos pos) { return filtered(chunk.getBlockState(pos)); }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public ChunkSkyLightSources getSkyLightSources() { return sources; }
        @Override public void findBlockLightSources(BiConsumer<BlockPos,BlockState> sink) {
            chunk.findBlockLightSources((pos,state) -> sink.accept(pos,filtered(state)));
        }
    }
}

package io.github.halfmasa.xaerobinding.feature.voxy.predict;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;

/** Run from an isolated test directory on the same classpath as VoxyPredictionSamplerTest. */
public final class PredictionCacheTest
{
    private static void check(boolean condition, String message)
    {
        if (!condition) throw new AssertionError(message);
    }

    private static void reject(String options)
    {
        try { PredictionDraft.parse(options); }
        catch (IllegalArgumentException expected) { return; }
        throw new AssertionError("Accepted invalid arguments: " + options);
    }

    public static void main(String[] args) throws Exception
    {
        var draft = PredictionDraft.parse("auto nether rectangle 4096c 1 here");
        check(draft.seed == null && draft.rx == 65536 && draft.rz == 1, "chunk radii");
        check(draft.position("overworld", -1, -8.5).equals(new PredictionDraft.Center(-1, -2)), "negative scaling");
        var fixed = PredictionDraft.parse("-9223372036854775808 overworld diamond 8c 22 -33");
        check(fixed.seed == Long.MIN_VALUE && fixed.rx == 128 && fixed.rz == 128, "min seed");
        check(fixed.position("nether", 2, 1).equals(new PredictionDraft.Center(22, -33)), "explicit center");
        reject("auto end circle 4097c");
        reject("auto unknown square 3");
        reject("auto nether circle 8 10");
        reject("9223372036854775808 end circle 1");
        reject("auto end ellipse 10 10 1 1 1");
        reject("auto overworld diamond 0");
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path world = Files.createTempDirectory(Path.of("."), "prediction-check-");
        Path dimension = world.resolve("overworld");
        PredictionStore old = PredictionStore.select(dimension, 123, 4);
        PredictionStore next = PredictionStore.select(dimension, 123, 4);
        var region = new Region(-1, 2);
        var sampler = PredictionSampler.create(123, "overworld", 4);
        // Finish an old, partially completed region *after* its replacement.
        long[][] before = new long[COUNT][], after = new long[COUNT][];
        before[0] = sampler.sample(-32, 64);
        after[COUNT - 1] = sampler.sample(-1, 95);
        next.write(region, after);
        old.write(region, before);
        long[][] merged = PredictionStore.active(dimension).read(region);
        check(Arrays.equals(merged[0], before[0]) && Arrays.equals(merged[COUNT-1], after[COUNT-1]), "lost checkpoint");
        check(Arrays.stream(merged).filter(c -> c != null).count() == 2, "unselected chunks changed");
        check(PredictionStore.select(dimension, 124, 4).read(region) == null, "seed isolation");
        check(PredictionStore.select(dimension, 123, 8).read(region) == null, "quality isolation");
        check(PredictionStore.select(world.resolve("nether"), 123, 4).read(region) == null, "dimension isolation");
        check(Arrays.deepEquals(merged, PredictionStore.select(dimension, 123, 4).read(region)), "restore selection");
        System.out.println("PredictionCache OK: bounds, scaling, late checkpoint merge, selection and isolation");
    }
}

package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import io.github.halfmasa.xaerobinding.XaeroWorldBinding;
import io.github.halfmasa.xaerobinding.config.Configs;
import me.cortex.voxy.client.VoxyClientInstance;
import me.cortex.voxy.commonImpl.VoxyCommon;
import me.cortex.voxy.commonImpl.WorldIdentifier;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.Level;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.concurrent.*;
import java.util.concurrent.atomic.*;

import static io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionArea.*;

/** One session-scoped task. All chat, world selection and renderer changes run on the client. */
public final class PredictionService
{
    public record Request(long seed, String dimension, String shape, int rx, int rz, int x, int z) {}
    public record Status(long id, Request request, String state, long done, long total, double speed, int step, String error) {}
    private static final Set<String> DIMENSIONS = Set.of("overworld", "nether", "end");
    private static long nextId;
    private static Job current;
    private static ClientLevel attached;
    private static Path root;
    private static String dimension;
    private static PredictionStore selected;
    private static boolean enabled;

    private PredictionService() {}

    private static String message(String key)
    {
        return Component.translatable("halfmasa.voxy.prediction.service." + key).getString();
    }

    private static String name(Level level)
    {
        if (level.dimension().equals(Level.OVERWORLD)) return "overworld";
        if (level.dimension().equals(Level.NETHER)) return "nether";
        if (level.dimension().equals(Level.END)) return "end";
        return null;
    }

    private static void attach(Minecraft client, boolean on)
    {
        attached = client.level;
        enabled = on;
        root = null;
        selected = null;
        dimension = null;
        if (!on || attached == null || !(VoxyCommon.getInstance() instanceof VoxyClientInstance instance)) return;
        WorldIdentifier world = WorldIdentifier.of(attached);
        if (world == null) return;
        String address = instance.getStorageBasePath().toAbsolutePath().normalize() + "|" + world.biomeSeed;
        root = client.gameDirectory.toPath().resolve(".voxy/halfmasa-prediction-v1").resolve(PredictionStore.hash(address));
        dimension = name(attached);
        if (dimension == null) return;
        try { selected = PredictionStore.active(root.resolve(dimension)); }
        catch (IOException e)
        {
            XaeroWorldBinding.LOGGER.warn("Cannot restore Voxy prediction selection", e);
            client.gui.hud.getChat().addClientSystemMessage(Component.literal(message("cache")));
        }
    }

    public static void start(Request request)
    {
        Minecraft client = Minecraft.getInstance();
        if (!Configs.VOXY_PREDICTION.getBooleanValue()) throw new IllegalArgumentException(message("disabled"));
        if (current != null && current.active()) throw new IllegalArgumentException(message("busy"));
        attach(client, true);
        if (root == null) throw new IllegalArgumentException(message("unavailable"));
        if (!DIMENSIONS.contains(request.dimension)) throw new IllegalArgumentException(message("dimension"));
        PredictionArea area;
        try { area = new PredictionArea(request.shape, request.x, request.z, request.rx, request.rz); }
        catch (IllegalArgumentException e) { throw new IllegalArgumentException(message("bounds"), e); }
        int step = Configs.voxyPredictStep();
        int requested = Configs.VOXY_PREDICT_THREADS.getIntegerValue();
        int threads = requested == 0 ? Math.clamp(Runtime.getRuntime().availableProcessors() / 2, 1, 4) : requested;
        try
        {
            PredictionStore store = PredictionStore.select(root.resolve(request.dimension), request.seed, step);
            if (request.dimension.equals(dimension)) selected = store;
            current = new Job(++nextId, request, area, store, threads);
        }
        catch (IOException e)
        {
            XaeroWorldBinding.LOGGER.warn("Cannot create Voxy prediction cache", e);
            throw new IllegalArgumentException(message("cache"), e);
        }
        current.begin();
        announce("started");
    }

    public static Status status() { return current == null ? null : current.status(); }

    private static void announce(String event)
    {
        current.lastMessage = System.nanoTime();
        Status snapshot = current.status();
        PredictionBar.update(snapshot);
        PredictionPanel.update(event, snapshot);
    }

    public static void pause()
    {
        if (current != null && current.state.equals("running"))
        {
            current.pauseTime = System.nanoTime();
            current.pausedCount = current.done.get();
            current.state = "paused";
            announce("paused");
        }
    }

    public static void resume()
    {
        if (current != null && current.state.equals("paused"))
        {
            current.pausedNanos += System.nanoTime() - current.pauseTime;
            current.state = "running";
            current.wake();
            announce("resumed");
        }
    }

    public static void stop()
    {
        if (current != null && current.active())
        {
            current.cancel();
            announce("stopped");
        }
    }

    public static void disconnect()
    {
        if (current != null && current.active()) current.cancel();
        current = null;
        enabled = false;
        attached = null;
        root = null;
        dimension = null;
        selected = null;
        PredictionBar.clear();
        PredictionPanel.reset();
    }

    public static void tick()
    {
        Minecraft client = Minecraft.getInstance();
        boolean on = Configs.VOXY_PREDICTION.getBooleanValue();
        if (!on && !enabled && current == null && !PredictionOverlay.pending()) return;
        if (client.level == null || client.getConnection() == null)
        {
            if (attached != null || current != null) disconnect();
            return;
        }
        if (attached != client.level || on != enabled || (on && root == null && VoxyCommon.getInstance() != null))
            attach(client, on);
        PredictionOverlay.tick(client.level, selected);
        Job job = current;
        if (job == null) return;
        if (!on)
        {
            if (job.active())
            {
                job.cancel();
                announce("disabled");
            }
            current = null;
            PredictionBar.clear();
            PredictionPanel.reset();
            return;
        }
        PredictionBar.update(job.status());
        if (!job.active()) return;
        job.updateRate(client.getFps());
        if (job.complete)
        {
            job.state = job.failure.get() == null ? "finished" : "failed";
            announce(job.state);
        }
        else if (job.state.equals("running") && Configs.VOXY_PREDICT_PROGRESS.getBooleanValue()
                && System.nanoTime() - job.lastMessage >= TimeUnit.SECONDS.toNanos(Configs.VOXY_PREDICT_INTERVAL.getIntegerValue()))
            announce("progress");
    }

    private static final class Job
    {
        private record Sample(long time, long chunks) {}
        private final java.util.ArrayDeque<Sample> history = new java.util.ArrayDeque<>();
        private final long id, total;
        private final Request request;
        private final PredictionArea area;
        private final PredictionStore store;
        private final int threads;
        private final AtomicLong done = new AtomicLong();
        private final AtomicReference<Throwable> failure = new AtomicReference<>();
        private volatile String state = "running";
        private volatile boolean complete;
        private volatile double delayRatio;
        private long lastMessage, pauseTime, pausedNanos, pausedCount;
        private double speed;

        Job(long id, Request request, PredictionArea area, PredictionStore store, int threads)
        {
            this.id = id;
            this.area = area;
            this.request = request;
            this.store = store;
            this.threads = threads;
            this.total = area.count();
            history.add(new Sample(System.nanoTime(), 0));
        }

        boolean active() { return state.equals("running") || state.equals("paused"); }

        Status status()
        {
            long count = state.equals("paused") ? pausedCount : done.get();
            return new Status(id, request, state, count, total, speed, store.step(), failure.get() == null ? "" : message("failed"));
        }

        void updateRate(int fps)
        {
            if (!state.equals("running")) return;
            long now = System.nanoTime() - pausedNanos;
            if (now - history.getLast().time < TimeUnit.MILLISECONDS.toNanos(250)) return;
            long count = done.get();
            history.addLast(new Sample(now, count));
            while (history.size() > 2 && now - history.getFirst().time > TimeUnit.SECONDS.toNanos(10))
                history.removeFirst();
            Sample start = history.getFirst();
            speed = (count - start.chunks) * 1e9 / (now - start.time);
            // Below 30 FPS spend proportionally less time on noise sampling. Smooth
            // the transition so a brief dip doesn't stall every worker at once.
            double target = fps <= 0 ? 0 : Math.clamp(30.0 / fps - 1.0, 0, 3);
            delayRatio = Configs.VOXY_PREDICT_THROTTLE.getBooleanValue() ? (delayRatio + target) / 2 : 0;
        }

        void begin()
        {
            Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY)
                    .name("HalfMasa prediction " + id).start(this::run);
        }

        synchronized void wake() { notifyAll(); }

        void cancel()
        {
            state = "stopped";
            wake();
        }

        private boolean ready() throws InterruptedException
        {
            if (state.equals("paused"))
            {
                synchronized (this)
                {
                    while (state.equals("paused") && failure.get() == null) wait();
                }
            }
            return active() && failure.get() == null;
        }

        private void fail(Throwable error)
        {
            if (failure.compareAndSet(null, error))
                XaeroWorldBinding.LOGGER.error("Voxy prediction failed for task {}", id, error);
            wake();
        }

        private void sample(List<PredictionWork> work, AtomicInteger cursor, long[][] chunks,
                            ThreadLocal<PredictionSampler> samplers)
        {
            try
            {
                while (ready())
                {
                    int i = cursor.getAndIncrement();
                    if (i >= work.size()) return;
                    PredictionWork tile = work.get(i);
                    PredictionSampler sampler = samplers.get();
                    if (!ready()) return;
                    long start = System.nanoTime();
                    tile.sample(sampler, chunks);
                    done.addAndGet(tile.side() * tile.side());
                    if (delayRatio > 0)
                        TimeUnit.NANOSECONDS.sleep((long) ((System.nanoTime() - start) * delayRatio));
                }
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                fail(e);
            }
            catch (RuntimeException | LinkageError e)
            {
                fail(e);
            }
        }

        private void run()
        {
            var factory = Thread.ofPlatform().daemon().priority(Thread.MIN_PRIORITY)
                    .name("HalfMasa prediction " + id + "/", 0).factory();
            try (var pool = Executors.newFixedThreadPool(threads, factory);
                 var writer = Executors.newSingleThreadExecutor(factory))
            {
                var samplers = ThreadLocal.withInitial(() ->
                        PredictionSampler.create(request.seed, request.dimension, store.step()));
                // Limit scratch memory for fine sampling. The Nether has shorter columns.
                int side = store.step() == 8 || (request.dimension.equals("nether") && store.step() == 4) ? 4 : 2;
                Future<?> pending = null;
                for (Region region : area.regions())
                {
                    if (!ready()) break;
                    long[][] existing = store.readForGeneration(region);
                    long[][] chunks = existing == null ? new long[COUNT][] : existing;
                    var plan = PredictionWork.plan(area, region, chunks, side);
                    done.addAndGet(plan.cached());
                    if (plan.work().isEmpty()) continue;
                    AtomicInteger cursor = new AtomicInteger();
                    int n = Math.min(threads, plan.work().size());
                    var tasks = new Future<?>[n];
                    for (int i = 0; i < n; i++)
                        tasks[i] = pool.submit(() -> sample(plan.work(), cursor, chunks, samplers));
                    for (var task : tasks) task.get();
                    // A single previous write may overlap this region's computation.
                    // On cancellation also checkpoint the partially sampled region.
                    if (pending != null) pending.get();
                    if (cursor.get() > 0)
                        pending = writer.submit(() -> {
                            try
                            {
                                store.write(region, chunks);
                                PredictionOverlay.changed(store, region);
                            }
                            catch (IOException | RuntimeException | LinkageError e)
                            {
                                // An IO failure must also wake a paused coordinator and its workers.
                                fail(e);
                            }
                        });
                }
                if (pending != null) pending.get();
            }
            catch (InterruptedException e)
            {
                Thread.currentThread().interrupt();
                fail(e);
            }
            catch (ExecutionException e)
            {
                fail(e.getCause());
            }
            catch (IOException | RuntimeException | LinkageError e)
            {
                fail(e);
            }
            finally
            {
                complete = true;
            }
        }
    }
}
//#endif

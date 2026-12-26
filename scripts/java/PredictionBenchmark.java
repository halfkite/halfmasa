package io.github.halfmasa.voxysmoke;

import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService.Request;
import net.minecraft.client.Minecraft;
import java.util.Locale;
import static io.github.halfmasa.voxysmoke.VoxySmoke.check;

/** Same requests for both versions, in a new client and a new world on every run. */
final class PredictionBenchmark {
    private static final Request[] REQUESTS = {
        new Request(123, "overworld", "square", 511, 511, 8192, 8192),
        new Request(123, "nether", "square", 511, 511, 8192, 8192),
        new Request(123, "overworld", "square", 255, 255, 768, -768),
        new Request(123, "overworld", "square", 1023, 1023, 3072, -3072),
        new Request(123, "nether", "rectangle", 2047, 1023, 3072, -3072)
    };
    private static int stage;
    private static long start, heap;
    private static int frames;
    private static boolean captured;

    static boolean step(Minecraft mc) {
        if (stage == REQUESTS.length) return true;
        Request r = REQUESTS[stage];
        if (start == 0) {
            start = System.nanoTime();
            heap = frames = 0;
            PredictionService.start(r);
        }
        var s = PredictionService.status();
        check(s != null && s.step() == 4 && !s.state().equals("failed"), "benchmark " + stage);
        var vm = Runtime.getRuntime();
        heap = Math.max(heap, vm.totalMemory() - vm.freeMemory());
        frames++;
        if (stage == 3 && !captured && s.done() * 2 >= s.total() && Boolean.getBoolean("halfmasa.test.predictionHud")) {
            captured = true;
            net.minecraft.client.Screenshot.grab(mc.gameDirectory, mc.gameRenderer.mainRenderTarget(),
                    message -> System.out.println("VOXY_SMOKE HUD " + message.getString()));
        }
        if (!s.state().equals("finished")) return false;
        double seconds = (System.nanoTime() - start) / 1e9;
        check(s.done() == s.total(), "incomplete benchmark");
        System.out.printf(Locale.ROOT, "VOXY_SMOKE BENCH %d %s %d chunks %.3f s %.1f chunks/s %.1f fps peakHeap=%.1f MiB%n",
                stage, r.dimension(), s.total(), seconds, s.total() / seconds, frames / seconds, heap / 1048576.0);
        start = 0;
        if (++stage < REQUESTS.length) return false;
        System.out.println("VOXY_SMOKE BENCH PASS");
        return true;
    }
}

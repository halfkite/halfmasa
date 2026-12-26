package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import io.github.halfmasa.xaerobinding.config.Configs;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionDraft.Center;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService.Request;
import io.github.halfmasa.xaerobinding.feature.voxy.predict.PredictionService.Status;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.world.level.Level;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;
import static net.minecraft.ChatFormatting.*;

public final class PredictionPanel
{
    private static final String COMMAND = "/voxy predict";
    private static final String KEY = "halfmasa.voxy.predict.";
    private static final Map<String, Runnable> actions = new HashMap<>();
    private static PredictionDraft draft;

    private PredictionPanel() {}

    public static void register(LiteralArgumentBuilder<FabricClientCommandSource> voxy)
    {
        // Consume even malformed arguments locally. A Brigadier parse failure can otherwise
        // fall through to the multiplayer server, including the user's seed.
        voxy.then(literal("predict").executes(context -> execute(""))
                .then(argument("options", StringArgumentType.greedyString())
                        .suggests((context, builder) -> suggest(builder))
                        .executes(context -> execute(StringArgumentType.getString(context, "options").strip()))));
    }

    public static void reset()
    {
        draft = null;
        actions.clear();
    }

    private static int execute(String options)
    {
        if (options.startsWith("@"))
        {
            Runnable action = actions.get(options);
            if (action == null) return error(text("expired"));
            action.run();
        }
        else if (options.equalsIgnoreCase("help")) help();
        else
        {
            if (!options.isEmpty())
            {
                if (active(PredictionService.status())) return error(text("busy"));
                try
                {
                    draft = PredictionDraft.parse(options);
                }
                catch (IllegalArgumentException e)
                {
                    return error(text(e.getMessage()));
                }
            }
            show();
        }
        return 1;
    }

    private static CompletableFuture<Suggestions> suggest(SuggestionsBuilder builder)
    {
        String input = builder.getRemainingLowerCase();
        int offset = input.lastIndexOf(' ') + 1;
        String prefix = input.substring(offset);
        SuggestionsBuilder next = builder.createOffset(builder.getStart() + offset);
        String[] args = input.substring(0, offset).strip().split("\\s+");
        List<String> options = List.of();
        if (offset == 0) options = List.of("help", "auto");
        else if (!args[0].equals("help") && !args[0].startsWith("@"))
        {
            if (args.length == 1) options = PredictionDraft.DIMENSIONS;
            else if (args.length == 2) options = PredictionDraft.SHAPES;
            else if (args.length == 3) options = PredictionDraft.RADII;
            else
            {
                boolean dual = args[2].equals("rectangle") || args[2].equals("ellipse");
                if (args.length == 4 && dual) options = List.of("here", "1024", "2048", "4096", "8192");
                else if (args.length == 4 || args.length == 5 && dual && !args[4].equals("here"))
                    options = List.of("here");
            }
        }
        for (String option : options)
            if (option.startsWith(prefix)) next.suggest(option, text("tip." +
                    (PredictionDraft.RADII.contains(option) ? "range" : option)));
        return next.buildFuture();
    }

    static MutableComponent text(String key, Object... args)
    {
        return Component.translatable(KEY + key, args);
    }

    private static void send(Component message)
    {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player != null) mc.gui.hud.getChat().addClientSystemMessage(message);
    }

    private static int error(Component reason)
    {
        send(Component.literal("[HalfMasa] ").withStyle(RED).append(reason)
                .append(Component.literal("  " + COMMAND + " help").withStyle(AQUA)
                        .withStyle(s -> s.withClickEvent(new ClickEvent.RunCommand(COMMAND + " help")))));
        return 0;
    }

    private static MutableComponent title(String key)
    {
        return Component.empty().append(Component.literal("[HalfMasa] ").withStyle(GOLD))
                .append(text(key).withStyle(YELLOW));
    }

    private static MutableComponent row(String key)
    {
        return Component.literal("\n").append(text(key).withStyle(GRAY));
    }

    // Buttons hold only an opaque, short-lived local action. Never embed a seed or accept
    // an untrusted, server-provided command as authorization to start or stop a job.
    private static MutableComponent button(Component label, String tip, ChatFormatting color, Runnable action)
    {
        String token = "@" + UUID.randomUUID();
        actions.put(token, action);
        return Component.literal(" [").append(label).append("]").withStyle(color).withStyle(style -> style
                .withHoverEvent(new HoverEvent.ShowText(text("tip." + tip)))
                .withClickEvent(new ClickEvent.RunCommand(COMMAND + " " + token)));
    }

    private static MutableComponent button(String label, ChatFormatting color, Runnable action)
    {
        return button(text(label), label, color, action);
    }

    private static MutableComponent choice(Component label, String tip, boolean selected, Runnable action)
    {
        return button(label, tip, selected ? GREEN : AQUA, () -> {
            action.run();
            show();
        });
    }

    private static boolean active(Status s)
    {
        return s != null && ("running".equals(s.state()) || "paused".equals(s.state()));
    }

    private static String dimension()
    {
        var key = Minecraft.getInstance().level.dimension();
        return key.equals(Level.NETHER) ? "nether" : key.equals(Level.END) ? "end" : "overworld";
    }

    private static Center position()
    {
        var player = Minecraft.getInstance().player;
        return draft.position(dimension(), player.getX(), player.getZ());
    }

    private static void input(String name, String initial, Consumer<String> apply)
    {
        var gui = Minecraft.getInstance().gui;
        gui.setScreen(new PredictionInputScreen(gui.screen(), name, initial, apply));
    }

    private static Component quality(int step)
    {
        return Component.translatable("halfmasa.config.extensions.label.voxyPredictQuality." +
                (step == 8 ? "fastest" : step == 2 ? "fine" : "balanced"));
    }

    private static Component radius(int rx, int rz)
    {
        return rx == rz ? text("radius", rx) : text("radii", rx, rz);
    }

    static void show()
    {
        Status s = PredictionService.status();
        if (active(s))
        {
            update(s.state().equals("paused") ? "paused" : "progress", s);
            return;
        }
        actions.clear();
        if (draft == null) draft = new PredictionDraft(dimension());
        MutableComponent panel = title("title");
        panel.append(row("seed"))
                .append(choice(text("auto"), "auto", draft.seed == null, () -> draft.seed = null))
                .append(button("manual", draft.seed == null ? AQUA : GREEN, () -> input("seed", "", draft::setSeed)));
        panel.append(row("dimension"));
        for (String dim : PredictionDraft.DIMENSIONS)
            panel.append(choice(text(dim), dim, draft.dimension.equals(dim), () -> draft.dimension = dim));
        panel.append(row("shape"));
        for (String shape : PredictionDraft.SHAPES)
            panel.append(choice(text(shape), shape, draft.shape.equals(shape), () -> {
                draft.shape = shape;
                if (!draft.twoRadii()) draft.rz = draft.rx;
            }));
        panel.append(row("range"));
        for (String number : PredictionDraft.RADII)
            panel.append(choice(Component.literal(number), "range", draft.rx == draft.rz &&
                    String.valueOf(draft.rx).equals(number), () -> draft.setRange(number)));
        panel.append(button(text("custom"), "range", AQUA, () -> input("range",
                draft.twoRadii() ? draft.rx + " " + draft.rz : String.valueOf(draft.rx), draft::setRange)));
        Center center = position();
        panel.append(row("center"))
                .append(choice(text("here"), "here", draft.center == null, () -> draft.center = null))
                .append(choice(text("origin"), "origin", new Center(0, 0).equals(draft.center),
                        () -> draft.center = new Center(0, 0)))
                .append(button(text("custom"), "center", draft.center != null && !draft.center.equals(new Center(0, 0))
                        ? GREEN : AQUA, () -> input("center", center.x() + " " + center.z(), draft::setCenter)));
        panel.append(row("quality"));
        for (int step : new int[]{8, 4, 2})
            panel.append(choice(quality(step), "step" + step, Configs.voxyPredictStep() == step, () -> {
                Configs.setVoxyPredictStep(step);
                new Configs().save();
            }));
        panel.append("\n").append(radius(draft.rx, draft.rz)).append(" · ").append(text("xz", center.x(), center.z()));
        if (draft.center == null && !dimension().equals(draft.dimension)
                && !dimension().equals("end") && !draft.dimension.equals("end"))
            panel.append(text("scaled").withStyle(YELLOW));
        boolean trees = Configs.VOXY_PREDICT_TREES.getBooleanValue();
        panel.append(row("trees")).append(choice(text(trees ? "trees.on" : "trees.off"), "trees", trees,
                () -> {
                    Configs.VOXY_PREDICT_TREES.setBooleanValue(!trees);
                    new Configs().save();
                }));
        if (!draft.dimension.equals("overworld") || Configs.voxyPredictStep() == 8)
            panel.append(text("trees.inactive").withStyle(GRAY));
        else if (trees) panel.append(Component.literal(" " + Configs.VOXY_PREDICT_DENSITY.getIntegerValue() + "%"));
        if (!Configs.VOXY_PREDICTION.getBooleanValue()) panel.append("\n").append(text("enable").withStyle(YELLOW));
        panel.append("\n").append(button("start", GREEN, PredictionPanel::start))
                .append(button("help", AQUA, PredictionPanel::help));
        send(panel);
    }

    private static void start()
    {
        if (active(PredictionService.status())) { error(text("busy")); return; }
        if (!Configs.VOXY_PREDICTION.getBooleanValue()) { error(text("enable")); return; }
        Long seed = draft.seed;
        if (seed == null)
        {
            var server = Minecraft.getInstance().getSingleplayerServer();
            var world = server == null ? null : server.getLevel(switch (draft.dimension)
            {
                case "nether" -> Level.NETHER;
                case "end" -> Level.END;
                default -> Level.OVERWORLD;
            });
            if (world == null) { error(text("seed.required")); return; }
            seed = world.getSeed();
        }
        Center pos = position();
        try
        {
            PredictionService.start(new Request(seed, draft.dimension, draft.shape, draft.rx, draft.rz, pos.x(), pos.z()));
        }
        catch (IllegalArgumentException e)
        {
            error(Component.literal(e.getMessage()));
        }
    }

    private static void help()
    {
        actions.clear();
        send(title("help.title")
                .append("\n").append(text("usage").withStyle(AQUA))
                .append("\n").append(Component.literal(COMMAND + " auto overworld circle 1024").withStyle(GREEN)
                        .withStyle(style -> style.withClickEvent(new ClickEvent.RunCommand(COMMAND + " auto overworld circle 1024"))
                                .withHoverEvent(new HoverEvent.ShowText(text("help.shape")))))
                .append("\n").append(text("help.seed"))
                .append("\n").append(text("help.shape"))
                .append("\n").append(text("tip.range"))
                .append("\n").append(text("tip.here"))
                .append("\n").append(text("help.surface"))
                .append("\n").append(text("enable").withStyle(GRAY))
                .append("\n").append(button("panel", GREEN, PredictionPanel::show)));
    }

    public static void update(String event, Status s)
    {
        actions.clear();
        if (Minecraft.getInstance().player == null || s == null) return;
        Request r = s.request();
        MutableComponent info = title(event).append(" · ").append(text(r.dimension())).append(" · ")
                .append(text(r.shape())).append(" · ").append(quality(s.step()));
        info.append("\n").append(radius(r.rx(), r.rz())).append(" · ").append(text("xz", r.x(), r.z()));
        double progress = s.total() == 0 ? 0 : Math.clamp((double) s.done() / s.total(), 0, 1);
        int bars = (int) (progress * 10);
        info.append("\n").append(Component.literal("■".repeat(bars)).withStyle(GREEN))
                .append(Component.literal("□".repeat(10 - bars)).withStyle(DARK_GRAY))
                .append(String.format(Locale.ROOT, " %.1f%% ", progress * 100))
                .append(text("count", group(s.done()), group(s.total())));
        if ("running".equals(s.state()) && s.speed() > 0 && Double.isFinite(s.speed()))
        {
            long seconds = (long) Math.ceil(Math.max(0, s.total() - s.done()) / s.speed());
            String eta = String.format(Locale.ROOT, "%02d:%02d:%02d", seconds / 3600, seconds / 60 % 60, seconds % 60);
            info.append("\n").append(text("speed", String.format(Locale.ROOT, "%.1f", s.speed()), eta));
        }
        if (s.error() != null && !s.error().isBlank()) info.append("\n").append(Component.literal(s.error()).withStyle(RED));
        info.append("\n");
        if (active(s))
        {
            boolean paused = "paused".equals(s.state());
            info.append(button(paused ? "resume" : "pause", paused ? GREEN : YELLOW, () ->
                    control(s, paused ? PredictionService::resume : PredictionService::pause)))
                    .append(button("stop", RED, () -> control(s, PredictionService::stop)))
                    .append(button("refresh", AQUA, PredictionPanel::show));
        }
        else
        {
            if (draft != null && Configs.VOXY_PREDICTION.getBooleanValue())
                info.append(button("start", GREEN, PredictionPanel::start));
            info.append(button("panel", AQUA, PredictionPanel::show));
        }
        send(info);
    }

    private static String group(long n) { return String.format(Locale.ROOT, "%,d", n); }

    private static void control(Status previous, Runnable action)
    {
        Status now = PredictionService.status();
        if (active(now) && now.id() == previous.id() && now.state().equals(previous.state())) action.run();
        else error(text("expired"));
    }
}
//#endif

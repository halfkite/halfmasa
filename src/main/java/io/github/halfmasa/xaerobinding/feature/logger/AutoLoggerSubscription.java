package io.github.halfmasa.xaerobinding.feature.logger;

//#if MC >= 1.21.1
import fi.dy.masa.malilib.interfaces.IClientTickHandler;
import io.github.halfmasa.xaerobinding.compat.MinecraftClientCompat;
import io.github.halfmasa.xaerobinding.config.Configs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Runs at most one automatic batch per play connection; all mutable state is client-thread only. */
public final class AutoLoggerSubscription implements IClientTickHandler {
    public static final AutoLoggerSubscription INSTANCE = new AutoLoggerSubscription();
    private static final int RESPONSE_TIMEOUT = 200, LIST_QUIET = 20, COMMAND_TREE_TIMEOUT = 200;
    private enum Phase { IDLE, DELAY, LIST, CLEAR, SEND, ACK }
    private Phase phase = Phase.IDLE;
    private ClientPacketListener connection;
    private long tick, due, deadline, lastRow;
    private boolean registered, header, reset;
    private int interval, invalid, skipped, confirmed;
    private List<LoggerPlan.Entry> entries = List.of();
    private final Map<String, LoggerPlan.Row> rows = new HashMap<>();
    private final Deque<LoggerPlan.Entry> queue = new ArrayDeque<>();
    private LoggerPlan.Entry pending;
    private String playerName;
    private AutoLoggerSubscription() {}
    public void markReceiverReady() { registered = true; }
    private boolean enabledFor(Minecraft c) {
        return Configs.AUTO_LOGGER_SUBSCRIPTION.getBooleanValue() &&
            (c.hasSingleplayerServer() ? Configs.LOGGER_SINGLEPLAYER.getBooleanValue() : Configs.LOGGER_MULTIPLAYER.getBooleanValue());
    }
    @Override public void onClientTick(Minecraft c) {
        tick++;
        ClientPacketListener now = c.getConnection();
        if (now != connection) {
            cancel(); connection = now;
            // First ready world tick will start the batch; no dimension/player identity tracking.
            phase = now == null ? Phase.IDLE : Phase.DELAY;
            due = -1;
        }
        if (phase == Phase.IDLE || now == null) return;
        if (!enabledFor(c)) { cancel(); return; }
        if (c.player == null || c.level == null) return;
        if (phase == Phase.DELAY && due == -1) {
            if (!prepare(c)) return;
        }
        switch (phase) {
            case DELAY -> {
                if (tick < due) return;
                //#if MC >= 26.4
                //$$ if (!validCommand(now, "log")) {
                //#else
                var log = now.getCommands().getRoot().getChild("log");
                if (log == null || log.getCommand() == null) {
                //#endif
                    if (tick >= deadline) fail(c, "no_command");
                    return;
                }
                //#if MC >= 26.4
                //$$ if (reset && !validCommand(now, "log clear")) {
                //#else
                if (reset && (log.getChild("clear") == null || log.getChild("clear").getCommand() == null)) {
                //#endif
                    fail(c, "no_command"); return;
                }
                phase = Phase.LIST; deadline = tick + RESPONSE_TIMEOUT; header = false;
                now.sendCommand("log");
            }
            case LIST -> {
                // The list is multi-packet and has no explicit terminator; wait for quiet.
                if (header && !rows.isEmpty() && tick - lastRow >= LIST_QUIET) plan(c);
                else if (tick >= deadline) fail(c, "list_timeout");
            }
            case CLEAR, ACK -> { if (tick >= deadline) fail(c, "reply_timeout"); }
            case SEND -> {
                if (tick < due) return;
                if (queue.isEmpty()) { finish(c); return; }
                pending = queue.removeFirst();
                phase = Phase.ACK; deadline = tick + RESPONSE_TIMEOUT;
                now.sendCommand(pending.command());
            }
            default -> {}
        }
    }
    private boolean prepare(Minecraft c) {
        if (!registered) { fail(c, "no_receiver"); return false; }
        LoggerPlan.Input input = LoggerPlan.parse(Configs.LOGGER_LIST.getStrings());
        entries = input.entries(); invalid = input.invalid(); reset = Configs.LOGGER_CLEAR.getBooleanValue();
        interval = Math.max(1, Configs.LOGGER_INTERVAL.getIntegerValue());
        if (entries.isEmpty()) {
            if (invalid != 0) fail(c, "invalid"); else cancel();
            return false;
        }
        if (reset && invalid != 0) { fail(c, "invalid"); return false; }
        playerName = c.player.getName().getString();
        due = tick + Math.max(0, Configs.LOGGER_DELAY.getIntegerValue());
        deadline = due + COMMAND_TREE_TIMEOUT;
        return true;
    }
    private void plan(Minecraft c) {
        // Never destroy old subscriptions when any desired logger/option was not observed.
        for (LoggerPlan.Entry e : entries) {
            LoggerPlan.Row row = rows.get(e.name());
            if (!LoggerPlan.supports(e, row) || !validCommand(e.command())) {
                if (reset) { fail(c, "unsupported"); return; }
                skipped++; continue;
            }
            if (LoggerPlan.needsCommand(e, row, reset)) queue.add(e);
            else skipped++;
        }
        if (reset && !queue.isEmpty()) {
            phase = Phase.CLEAR; deadline = tick + RESPONSE_TIMEOUT;
            connection.sendCommand("log clear");
        } else { phase = Phase.SEND; due = tick + interval; }
    }
    private boolean validCommand(String command) {
        return validCommand(connection, command);
    }

    private static boolean validCommand(ClientPacketListener connection, String command) {
        //#if MC >= 26.4
        //$$ var parsed = connection.commandSuggestions().parse(command, connection.getSuggestionsProvider()).parseResults();
        //#else
        var parsed = connection.getCommands().parse(command, connection.getSuggestionsProvider());
        //#endif
        return !parsed.getReader().canRead() && parsed.getExceptions().isEmpty()
                && parsed.getContext().getCommand() != null;
    }
    /** Returns whether this is an internal response to our list query. */
    public boolean onSystemMessage(Minecraft c, Component message) {
        if (connection == null || c.getConnection() != connection || !enabledFor(c)) return false;
        String s = message.getString().strip();
        switch (phase) {
            case LIST -> {
                if (!header && s.equals("_____________________")) return true;
                if (s.equals("Available logging options:")) {
                    header = true;
                    rows.clear();
                    lastRow = tick;
                    return true;
                }
                if (header) {
                    var row = LoggerPlan.parseRow(s);
                    if (row.isPresent()) {
                        rows.put(row.get().getKey(), row.get().getValue());
                        lastRow = tick;
                        return true;
                    }
                }
            }
            case CLEAR -> {
                if (s.equals("Unsubscribed from all logs")) { phase = Phase.SEND; due = tick + interval; }
                else if (s.equals("No player specified")) fail(c, "rejected");
            }
            case ACK -> {
                if (pending != null && LoggerPlan.confirmed(pending, s, playerName)) {
                    confirmed++; pending = null; phase = Phase.SEND; due = tick + interval;
                } else if (s.startsWith("Unknown logger:") || s.startsWith("Invalid option:") ||
                        s.equals("No player specified") || (pending != null && s.equals(playerName + " unsubscribed from " + pending.name() + "."))) {
                    // A racing manual toggle can undo the subscription. Never blindly retry.
                    fail(c, "rejected");
                }
            }
            default -> {}
        }
        return false;
    }

    public boolean clearNow() {
        Minecraft client = Minecraft.getInstance();
        ClientPacketListener current = client.getConnection();
        if (current == null || client.player == null || client.level == null) return false;
        if (phase != Phase.IDLE && connection == current) return false;
        //#if MC >= 26.4
        //$$ if (!validCommand(current, "log clear")) {
        //#else
        var log = current.getCommands().getRoot().getChild("log");
        var clear = log == null ? null : log.getChild("clear");
        if (clear == null || clear.getCommand() == null) {
        //#endif
            notice(client, "no_command");
            return false;
        }
        cancel();
        connection = current;
        current.sendCommand("log clear");
        return true;
    }

    public boolean applyNow() {
        Minecraft c = Minecraft.getInstance();
        if (c.getConnection() == null || c.player == null || c.level == null || !enabledFor(c)) return false;
        if (phase != Phase.IDLE && connection == c.getConnection()) return false;
        cancel(); connection = c.getConnection(); phase = Phase.DELAY; due = -1;
        return true;
    }
    private void finish(Minecraft c) {
        notice(c, "done", confirmed, skipped, invalid); cancel();
    }
    private void fail(Minecraft c, String code) {
        notice(c, code); cancel();
    }
    private static void notice(Minecraft c, String key, Object... args) {
        if (Configs.LOGGER_FEEDBACK.getBooleanValue() && c.player != null)
            MinecraftClientCompat.setOverlayMessage(c, Component.translatable("halfmasa.message.auto_logger." + key, args), false);
    }
    private void cancel() {
        phase = Phase.IDLE; due = 0; deadline = 0; lastRow = 0;
        header = false; reset = false; entries = List.of(); rows.clear(); queue.clear(); pending = null;
        playerName = null; confirmed = 0; skipped = 0; invalid = 0;
    }
}
//#endif

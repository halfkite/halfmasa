package io.github.halfmasa.xaerobinding.feature.logger;

//#if MC >= 1.21.1
import java.util.*;
import java.util.regex.*;

/** Independent parser and planner for the Carpet LogCommand protocol. */
public final class LoggerPlan {
    private LoggerPlan() {}
    private static final Pattern ENTRY = Pattern.compile("([A-Za-z0-9_.:-]+)(?: +([A-Za-z0-9_.:+,-]+|\"[A-Za-z0-9_.:+, /-]+\"))?");
    private static final Pattern ROW = Pattern.compile("^\\s*-\\s+([A-Za-z0-9_.:-]+):\\s*(.*?)\\s*$");
    private static final Pattern OPTION = Pattern.compile("\\[([^\\[\\]]+)\\]");
    public record Entry(String name, String option) {
        public String command() { return "log " + name + (option == null ? "" : " " + option); }
        public String optionValue() { return option == null ? null : option.startsWith("\"") ? option.substring(1, option.length()-1) : option; }
    }
    public record Row(boolean subscribed, Set<String> options) {}
    public record Input(List<Entry> entries, int invalid) {}
    public static Input parse(List<String> values) {
        Map<String, Entry> unique = new LinkedHashMap<>();
        int invalid = 0;
        for (String value : values) {
            if (value == null || value.isBlank()) continue;
            String s = value.strip();
            if (s.startsWith("/log ")) s = s.substring(5).strip();
            else if (s.startsWith("log ")) s = s.substring(4).strip();
            Matcher m = ENTRY.matcher(s);
            if (s.length() > 240 || !m.matches() || m.group(1).equalsIgnoreCase("clear")
                    || (m.group(2) != null && m.group(2).replace("\"", "").equalsIgnoreCase("clear"))) {
                invalid++; continue;
            }
            Entry e = new Entry(m.group(1), m.group(2));
            unique.put(e.name(), e); // Last configuration for a logger wins.
        }
        return new Input(List.copyOf(unique.values()), invalid);
    }
    public static Optional<Map.Entry<String, Row>> parseRow(String text) {
        Matcher m = ROW.matcher(text);
        if (!m.matches()) return Optional.empty();
        String body = m.group(2).strip();
        boolean subscribed = body.endsWith("[X]");
        Set<String> options = new LinkedHashSet<>();
        Matcher o = OPTION.matcher(body);
        boolean subscribe = false;
        while (o.find()) {
            String name = o.group(1).strip();
            if (name.equals("X")) continue;
            if (name.equals("Subscribe")) { subscribe = true; continue; }
            options.add(name);
        }
        // Refuse unknown/localized or empty rows rather than guess subscription state.
        if (!subscribed && !subscribe && options.isEmpty()) return Optional.empty();
        if (subscribed && subscribe) return Optional.empty();
        return Optional.of(Map.entry(m.group(1), new Row(subscribed, Set.copyOf(options))));
    }
    public static boolean supports(Entry e, Row row) {
        return row != null && (e.option() == null || row.options().contains(e.optionValue()));
    }
    public static boolean needsCommand(Entry e, Row row, boolean reset) {
        return reset || e.option() != null || !row.subscribed();
    }
    public static boolean confirmed(Entry entry, String text, String playerName) {
        String s = text.strip();
        if (entry.option() == null) return s.equals(playerName + " subscribed to " + entry.name() + ".");
        return s.equals("Subscribed to " + entry.name() + "(" + entry.optionValue() + ")");
    }
}
//#endif

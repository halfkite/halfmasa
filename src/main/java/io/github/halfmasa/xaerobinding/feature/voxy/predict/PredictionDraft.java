package io.github.halfmasa.xaerobinding.feature.voxy.predict;

//#if MC == 26.3
import java.util.List;
import java.util.Locale;

/** One local draft, never serialized to a chat button or a settings file. */
final class PredictionDraft
{
    static final List<String> DIMENSIONS = List.of("overworld", "nether", "end");
    static final List<String> SHAPES = List.of("circle", "square", "rectangle", "ellipse", "diamond");
    static final List<String> RADII = List.of("1024", "2048", "4096", "8192");
    record Center(int x, int z) {}

    String dimension;
    String shape = "circle";
    Long seed; // null selects the singleplayer generator's seed
    int rx = 1024, rz = rx;
    Center center; // null follows the player's position until Start

    PredictionDraft(String dimension)
    {
        this.dimension = dimension;
    }

    boolean twoRadii()
    {
        return shape.equals("rectangle") || shape.equals("ellipse");
    }

    static PredictionDraft parse(String text)
    {
        String[] words = text.split("\\s+");
        if (words.length < 4) throw new IllegalArgumentException("usage");
        String dimension = words[1].toLowerCase(Locale.ROOT);
        String shape = words[2].toLowerCase(Locale.ROOT);
        if (!DIMENSIONS.contains(dimension)) throw new IllegalArgumentException("dimension.invalid");
        if (!SHAPES.contains(shape)) throw new IllegalArgumentException("shape.invalid");
        PredictionDraft draft = new PredictionDraft(dimension);
        if (!words[0].equalsIgnoreCase("auto")) draft.setSeed(words[0]);
        draft.shape = shape;
        int end = words.length;
        boolean here = words[end - 1].equalsIgnoreCase("here");
        if (here) end--;
        int count = end - 3;
        if (!here && count > 2)
        {
            draft.setCenter(words[end - 2] + " " + words[end - 1]);
            count -= 2;
        }
        if (count < 1 || count > 2) throw new IllegalArgumentException("usage");
        draft.setRange(count == 1 ? words[3] : words[3] + " " + words[4]);
        return draft;
    }

    void setSeed(String text)
    {
        if (text.isBlank()) throw new IllegalArgumentException("seed.invalid");
        // Use the same text-seed hash as vanilla, but never reinterpret an overflowing number as text.
        try
        {
            seed = text.matches("[+-]?[0-9]+") ? Long.parseLong(text) : (long) text.hashCode();
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException("seed.invalid", e);
        }
    }

    void setRange(String text)
    {
        String[] sizes = text.split("\\s+");
        if (sizes.length > (twoRadii() ? 2 : 1)) throw new IllegalArgumentException("range.invalid");
        int x = radius(sizes[0]);
        int z = sizes.length == 2 ? radius(sizes[1]) : x;
        rx = x;
        rz = z;
    }

    private static int radius(String value)
    {
        boolean chunks = value.endsWith("c") || value.endsWith("C");
        String raw = chunks ? value.substring(0, value.length() - 1) : value;
        int unit = chunks ? 16 : 1;
        int n;
        try
        {
            n = Integer.parseInt(raw);
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException("range.invalid", e);
        }
        if (n < 1 || n > PredictionArea.MAX_RADIUS / unit) throw new IllegalArgumentException("range.invalid");
        return n * unit;
    }

    void setCenter(String text)
    {
        String[] coords = text.split("\\s+");
        if (coords.length != 2) throw new IllegalArgumentException("center.invalid");
        try
        {
            center = new Center(Integer.parseInt(coords[0]), Integer.parseInt(coords[1]));
        }
        catch (NumberFormatException e)
        {
            throw new IllegalArgumentException("center.invalid", e);
        }
    }

    Center position(String from, double x, double z)
    {
        if (center != null) return center;
        double scale = from.equals("overworld") && dimension.equals("nether") ? 1.0 / 8
                : from.equals("nether") && dimension.equals("overworld") ? 8.0 : 1.0;
        return new Center((int) Math.floor(x * scale), (int) Math.floor(z * scale));
    }
}
//#endif

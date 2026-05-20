package quickgui.model;

// Maps a numeric range to a category name.
// e.g. range(1, 3) -> "bad" means values 1-3 are categorized as "bad".
public class RangeMapping {
    private final int min;
    private final int max;
    private final String category;

    public RangeMapping(int min, int max, String category) {
        this.min = min;
        this.max = max;
        this.category = category;
    }

    public int    getMin()      { return min; }
    public int    getMax()      { return max; }
    public String getCategory() { return category; }

    // returns true if the given value falls within this range (inclusive)
    public boolean matches(int value) {
        return value >= min && value <= max;
    }
}

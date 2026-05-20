package quickgui.model;

// Numeric value must fall within the given range (inclusive).
// Implicitly requires numeric input — only valid on TextField.
public class RangeValidationRule extends ValidationRule {
    private final int min;
    private final int max;

    public RangeValidationRule(int min, int max, String message) {
        super(message);
        this.min = min;
        this.max = max;
    }

    public int getMin() { return min; }
    public int getMax() { return max; }

    @Override
    public boolean validate(String value) {
        if (value == null || value.trim().isEmpty()) return false;
        try {
            double num = Double.parseDouble(value.trim());
            return num >= min && num <= max;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        // Range is a numeric rule — only for TextField
        return TextField.class.isAssignableFrom(widgetType);
    }
}

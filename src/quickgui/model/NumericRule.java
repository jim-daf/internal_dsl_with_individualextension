package quickgui.model;

// Value must be parseable as a number.
// Applies to: TextField (for numeric input fields)
public class NumericRule extends ValidationRule {

    public NumericRule(String message) {
        super(message);
    }

    @Override
    public boolean validate(String value) {
        if (value == null || value.trim().isEmpty()) return false;
        try {
            Double.parseDouble(value.trim());
            return true;
        } catch (NumberFormatException e) {
            return false;
        }
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType);
    }
}

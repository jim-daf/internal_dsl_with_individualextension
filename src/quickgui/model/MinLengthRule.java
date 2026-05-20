package quickgui.model;

// Minimum character count. Only valid on text-type fields (TextField, TextArea),
// NOT on numeric fields — professor's requirement.
public class MinLengthRule extends ValidationRule {
    private final int minLength;

    public MinLengthRule(int minLength, String message) {
        super(message);
        if (minLength <= 0) {
            throw new IllegalArgumentException("minLength must be > 0, got: " + minLength);
        }
        this.minLength = minLength;
    }

    public int getMinLength() { return minLength; }

    @Override
    public boolean validate(String value) {
        return value != null && value.length() >= minLength;
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        // Only applies to text-type fields, NOT numeric fields
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

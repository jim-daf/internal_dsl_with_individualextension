package quickgui.model;

// Maximum character count. Only valid on text-type fields (TextField, TextArea),
// NOT on numeric fields — professor's requirement.
public class MaxLengthRule extends ValidationRule {
    private final int maxLength;

    public MaxLengthRule(int maxLength, String message) {
        super(message);
        if (maxLength <= 0) {
            throw new IllegalArgumentException("maxLength must be > 0, got: " + maxLength);
        }
        this.maxLength = maxLength;
    }

    public int getMaxLength() { return maxLength; }

    @Override
    public boolean validate(String value) {
        return value == null || value.length() <= maxLength;
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        // Only applies to text-type fields, NOT numeric fields
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

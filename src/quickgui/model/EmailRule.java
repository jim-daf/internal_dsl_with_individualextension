package quickgui.model;

// Shorthand for a standard email regex pattern.
// Applies to: TextField
public class EmailRule extends ValidationRule {
    private static final String EMAIL_REGEX =
        "^[\\w.+-]+@[\\w.-]+\\.[a-zA-Z]{2,}$";

    public EmailRule(String message) {
        super(message);
    }

    @Override
    public boolean validate(String value) {
        return value != null && value.matches(EMAIL_REGEX);
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType);
    }
}

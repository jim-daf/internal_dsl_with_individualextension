package quickgui.model;

// Field must not be empty.
// Applies to: TextField, TextArea
public class RequiredRule extends ValidationRule {

    public RequiredRule(String message) {
        super(message);
    }

    @Override
    public boolean validate(String value) {
        return value != null && !value.trim().isEmpty();
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

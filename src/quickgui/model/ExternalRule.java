package quickgui.model;

import java.util.function.Predicate;

// Allows externally-written complex validation functions.
// Professor's requirement: allow more complex functions written externally.
// The user provides a Predicate<String> that performs the validation.
public class ExternalRule extends ValidationRule {
    private final Predicate<String> validator;

    public ExternalRule(Predicate<String> validator, String message) {
        super(message);
        this.validator = validator;
    }

    @Override
    public boolean validate(String value) {
        return validator.test(value);
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        // External rules can apply to any text-input widget
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

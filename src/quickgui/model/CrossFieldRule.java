package quickgui.model;

import java.util.function.BiPredicate;

// Fully general cross-field rule: user-supplied predicate of
// (this field's value, FieldContext over all other named fields).
//
// Example uses:
//   - "shipping address required unless 'sameAsBilling' is checked"
//   - "end date must be after start date"
//   - "at least one of email/phone must be filled"
public class CrossFieldRule extends ValidationRule {
    private final BiPredicate<String, FieldContext> validator;

    public CrossFieldRule(BiPredicate<String, FieldContext> validator, String message) {
        super(message);
        this.validator = validator;
    }

    @Override
    public boolean validate(String value, FieldContext ctx) {
        return validator.test(value, ctx);
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

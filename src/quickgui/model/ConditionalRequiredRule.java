package quickgui.model;

import java.util.function.Predicate;

// Required only when a context-dependent condition holds. Lets a form express
// rules like "phone is required if the user picked SMS as contact method"
// or "shipping address is required when sameAsBilling is empty".
public class ConditionalRequiredRule extends ValidationRule {
    private final Predicate<FieldContext> condition;

    public ConditionalRequiredRule(Predicate<FieldContext> condition, String message) {
        super(message);
        this.condition = condition;
    }

    @Override
    public boolean validate(String value, FieldContext ctx) {
        // If the condition does not hold, the rule is inert (passes).
        if (!condition.test(ctx)) return true;
        return value != null && !value.trim().isEmpty();
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

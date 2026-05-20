package quickgui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Holds a list of ValidationRule objects attached to a text input widget.
// Two evaluation modes:
//   * validate(value)             — legacy: stop at first failure, return its message
//   * validateAll(value, ctx)     — accumulate every failure with its severity
//
// validateAll powers the multi-line error display and the severity-aware
// enableWhenValid logic (warnings do not block submission).
public class ValidationBlock {
    private final List<ValidationRule> rules = new ArrayList<>();

    public void addRule(ValidationRule rule) {
        rules.add(rule);
    }

    public List<ValidationRule> getRules() {
        return Collections.unmodifiableList(rules);
    }

    // Returns the most recently added rule, or null if the block is empty.
    // Used by builder modifiers like .asWarning() that flip the last rule.
    public ValidationRule getLastRule() {
        return rules.isEmpty() ? null : rules.get(rules.size() - 1);
    }

    // Legacy: returns the first failing rule's message, or null if all pass.
    // Kept so older interpreter paths and tests keep compiling.
    public String validate(String value) {
        for (ValidationRule rule : rules) {
            if (!rule.validate(value)) {
                return rule.getMessage();
            }
        }
        return null;
    }

    // Accumulates every failing rule as a ValidationResult, preserving order.
    // Cross-field rules see the supplied FieldContext; value-only rules
    // ignore it via the default delegating overload on ValidationRule.
    public List<ValidationResult> validateAll(String value, FieldContext ctx) {
        List<ValidationResult> results = new ArrayList<>();
        for (ValidationRule rule : rules) {
            if (!rule.validate(value, ctx)) {
                results.add(new ValidationResult(rule.getMessage(), rule.getSeverity()));
            }
        }
        return results;
    }

    // True when there is at least one ERROR-severity failure in `results`.
    public static boolean hasError(List<ValidationResult> results) {
        for (ValidationResult r : results) {
            if (r.isError()) return true;
        }
        return false;
    }

    // Checks that all rules in this block are applicable to the given widget type.
    // Throws IllegalStateException if any rule is not allowed on that widget type.
    public void checkApplicability(Class<? extends Widget> widgetType) {
        for (ValidationRule rule : rules) {
            if (!rule.appliesTo(widgetType)) {
                throw new IllegalStateException(
                    "Validation rule '" + rule.getClass().getSimpleName()
                    + "' cannot be applied to " + widgetType.getSimpleName()
                    + ". " + rule.getMessage());
            }
        }
    }
}

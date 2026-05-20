package quickgui.dsl;

import quickgui.model.*;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

// Builder for a validate { ... } block attached to a text input field.
// Lets users chain validation rules fluently.
//
// Usage:
//   .textField("email", 25).validate()
//       .required("Email is required")
//       .email("Please enter a valid email")
//   .endValidate()
public class ValidateBuilder<P> {
    private final ValidationBlock block = new ValidationBlock();
    private final P parent;
    private final java.util.function.Consumer<ValidationBlock> addToParent;

    ValidateBuilder(P parent, java.util.function.Consumer<ValidationBlock> addToParent) {
        this.parent = parent;
        this.addToParent = addToParent;
    }

    // --- Validation rules ---

    public ValidateBuilder<P> required(String message) {
        block.addRule(new RequiredRule(message));
        return this;
    }

    public ValidateBuilder<P> minLength(int n, String message) {
        block.addRule(new MinLengthRule(n, message));
        return this;
    }

    public ValidateBuilder<P> maxLength(int n, String message) {
        block.addRule(new MaxLengthRule(n, message));
        return this;
    }

    public ValidateBuilder<P> pattern(String regex, String message) {
        block.addRule(new PatternRule(regex, message));
        return this;
    }

    public ValidateBuilder<P> email(String message) {
        block.addRule(new EmailRule(message));
        return this;
    }

    public ValidateBuilder<P> numeric(String message) {
        block.addRule(new NumericRule(message));
        return this;
    }

    public ValidateBuilder<P> range(int min, int max, String message) {
        block.addRule(new RangeValidationRule(min, max, message));
        return this;
    }

    // External validation function — professor's requirement
    public ValidateBuilder<P> external(Predicate<String> validator, String message) {
        block.addRule(new ExternalRule(validator, message));
        return this;
    }

    // Cross-field equality (e.g. "confirm password" matches "password").
    public ValidateBuilder<P> matchesField(String otherFieldName, String message) {
        block.addRule(new MatchesFieldRule(otherFieldName, message));
        return this;
    }

    // Fully general cross-field rule — predicate over (this value, every other named field).
    public ValidateBuilder<P> crossField(BiPredicate<String, FieldContext> validator, String message) {
        block.addRule(new CrossFieldRule(validator, message));
        return this;
    }

    // Required only when the condition holds against the current FieldContext.
    public ValidateBuilder<P> requiredWhen(Predicate<FieldContext> condition, String message) {
        block.addRule(new ConditionalRequiredRule(condition, message));
        return this;
    }

    // Email-verification rule: passes only after the user enters the 6-digit
    // code we emailed them. The EmailSender is pluggable.
    public ValidateBuilder<P> verifyEmail(EmailSender sender, String message) {
        block.addRule(new EmailVerificationRule(sender, message));
        return this;
    }

    // Flip the most recently added rule from ERROR to WARNING.
    public ValidateBuilder<P> asWarning() {
        ValidationRule last = block.getLastRule();
        if (last == null) {
            throw new IllegalStateException(
                "asWarning() must follow a validation rule inside this validate block");
        }
        last.setSeverity(Severity.WARNING);
        return this;
    }

    // Close the validate block and return to the parent builder
    public P endValidate() {
        addToParent.accept(block);
        return parent;
    }
}

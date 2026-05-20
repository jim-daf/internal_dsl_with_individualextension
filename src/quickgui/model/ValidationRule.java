package quickgui.model;

// Abstract base for all validation rules.
// Each rule carries an error message and a severity (ERROR by default).
//
// Rules may opt into cross-field awareness by overriding the (String, FieldContext)
// overload; rules that only care about their own value continue to override the
// single-argument validate(String).
public abstract class ValidationRule {
    private final String message;
    private Severity severity = Severity.ERROR;

    protected ValidationRule(String message) {
        this.message = message;
    }

    public String   getMessage()  { return message; }
    public Severity getSeverity() { return severity; }

    // Promote/demote this rule's severity. Used by the .asWarning() builder
    // modifier to flip the most recently added rule.
    public void setSeverity(Severity severity) { this.severity = severity; }

    // Simple rules override this — value-only validation.
    public boolean validate(String value) { return true; }

    // Cross-field rules override this — value plus a read-only view of every
    // other named text field. Default delegates to the simple form so legacy
    // rules pick up no obligation.
    public boolean validate(String value, FieldContext ctx) {
        return validate(value);
    }

    // Returns the set of widget types this rule is allowed on.
    // Used for compile-time rule applicability checking.
    public abstract boolean appliesTo(Class<? extends Widget> widgetType);
}

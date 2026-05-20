package quickgui.model;

// A single failure produced by a ValidationRule — the message to surface
// and how strongly it should be reported.
public class ValidationResult {
    private final String message;
    private final Severity severity;

    public ValidationResult(String message, Severity severity) {
        this.message = message;
        this.severity = severity;
    }

    public String   getMessage()  { return message; }
    public Severity getSeverity() { return severity; }
    public boolean  isError()     { return severity == Severity.ERROR; }
    public boolean  isWarning()   { return severity == Severity.WARNING; }
}

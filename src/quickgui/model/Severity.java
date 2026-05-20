package quickgui.model;

// Severity level of a validation rule. ERRORs block enableWhenValid buttons;
// WARNINGs surface in the UI but do not block form submission.
public enum Severity {
    ERROR,
    WARNING
}

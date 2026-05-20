package quickgui.dsl;

import quickgui.model.*;

import java.util.function.BiPredicate;
import java.util.function.Predicate;

// Shared base class for WindowBuilder and PanelBuilder.
// Has all the methods for adding widgets (label, button, textField, etc.)
// and inline validation methods (required, minLength, email, etc.).
// Uses generics so that each method returns the right builder type (CRTP pattern).
public abstract class ContainerBuilder<SELF extends ContainerBuilder<SELF>> {

    // subclasses must implement these two
    protected abstract SELF self();
    protected abstract void addChildToModel(GUIElement child);

    // --- Inline validation state ---
    // Tracks the last text field/area so validation methods can attach rules to it.
    // Validation is auto-finalized when the next widget is added or the container closes.
    private Widget currentValidatingField;
    private ValidationBlock currentValidationBlock;

    // Finalize any pending validation block and attach it to the current field.
    // Called automatically before adding a new child or closing a container.
    protected void finalizeValidation() {
        if (currentValidationBlock != null && currentValidatingField != null) {
            if (currentValidatingField instanceof TextField) {
                ((TextField) currentValidatingField).setValidation(currentValidationBlock);
            } else if (currentValidatingField instanceof TextArea) {
                ((TextArea) currentValidatingField).setValidation(currentValidationBlock);
            }
        }
        currentValidatingField = null;
        currentValidationBlock = null;
    }

    private void ensureValidationBlock() {
        if (currentValidatingField == null) {
            throw new IllegalStateException("No text field or text area to validate");
        }
        if (currentValidationBlock == null) {
            currentValidationBlock = new ValidationBlock();
        }
    }

    // --- Validation rule methods (chainable on any text field / text area) ---

    public SELF required(String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new RequiredRule(message));
        return self();
    }

    public SELF minLength(int n, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new MinLengthRule(n, message));
        return self();
    }

    public SELF maxLength(int n, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new MaxLengthRule(n, message));
        return self();
    }

    public SELF pattern(String regex, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new PatternRule(regex, message));
        return self();
    }

    public SELF email(String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new EmailRule(message));
        return self();
    }

    public SELF numeric(String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new NumericRule(message));
        return self();
    }

    public SELF range(int min, int max, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new RangeValidationRule(min, max, message));
        return self();
    }

    // External validation function
    public SELF external(Predicate<String> validator, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new ExternalRule(validator, message));
        return self();
    }

    // Cross-field equality. Common case: "confirm password" must equal "password".
    public SELF matchesField(String otherFieldName, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new MatchesFieldRule(otherFieldName, message));
        return self();
    }

    // Fully general cross-field rule. The predicate gets (this field's value,
    // a live read-only view of every other named field).
    public SELF crossField(BiPredicate<String, FieldContext> validator, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new CrossFieldRule(validator, message));
        return self();
    }

    // Required only when the supplied condition holds against the FieldContext.
    // Example: requiredWhen(c -> c.get("contactMethod").equals("phone"), ...)
    public SELF requiredWhen(Predicate<FieldContext> condition, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new ConditionalRequiredRule(condition, message));
        return self();
    }

    // Email-verification rule: the field is valid only after the user proves
    // control of the typed address by entering a 6-digit code we email them.
    // The EmailSender is pluggable (ConsoleEmailSender for demos, SMTP for prod).
    public SELF verifyEmail(EmailSender sender, String message) {
        ensureValidationBlock();
        currentValidationBlock.addRule(new EmailVerificationRule(sender, message));
        return self();
    }

    // Modifier on the most recently added text field: mark it as a password
    // input. The interpreter renders a JPasswordField (bullets) and attaches
    // an eye toggle button to flip visibility on demand.
    //
    //     .textField("password", 20).password()
    //         .required(...)
    //         .minLength(8, ...)
    public SELF password() {
        if (!(currentValidatingField instanceof TextField)) {
            throw new IllegalStateException(
                "password() must follow a textField(...) call on the same builder");
        }
        ((TextField) currentValidatingField).setPassword(true);
        return self();
    }

    // Modifier: flip the most recently added rule from ERROR (default) to WARNING.
    // Chained directly after a rule:
    //     .email("Looks unusual but allowed").asWarning()
    public SELF asWarning() {
        if (currentValidationBlock == null || currentValidationBlock.getLastRule() == null) {
            throw new IllegalStateException(
                "asWarning() must follow a validation rule on the current field");
        }
        currentValidationBlock.getLastRule().setSeverity(Severity.WARNING);
        return self();
    }

    // --- Label ---

    public SELF label(String text) {
        finalizeValidation();
        Label lbl = new Label(text, text);
        addChildToModel(lbl);
        return self();
    }

    // --- Button ---

    public SELF button(String text) {
        finalizeValidation();
        Button btn = new Button(text, text);
        addChildToModel(btn);
        return self();
    }

    // button with a click handler
    public SELF button(String text, Runnable action) {
        finalizeValidation();
        Button btn = new Button(text, text);
        btn.setAction(action);
        addChildToModel(btn);
        return self();
    }

    // button that is disabled until all validated fields pass
    public SELF buttonEnableWhenValid(String text) {
        finalizeValidation();
        Button btn = new Button(text, text);
        btn.setEnableWhenValid(true);
        addChildToModel(btn);
        return self();
    }

    // button with action that is disabled until all validated fields pass
    public SELF buttonEnableWhenValid(String text, Runnable action) {
        finalizeValidation();
        Button btn = new Button(text, text);
        btn.setAction(action);
        btn.setEnableWhenValid(true);
        addChildToModel(btn);
        return self();
    }

    // --- TextField ---

    public SELF textField(String name) {
        finalizeValidation();
        TextField tf = new TextField(name);
        addChildToModel(tf);
        currentValidatingField = tf;
        return self();
    }

    // text field with column width
    public SELF textField(String name, int columns) {
        finalizeValidation();
        TextField tf = new TextField(name);
        tf.setColumns(columns);
        addChildToModel(tf);
        currentValidatingField = tf;
        return self();
    }

    // password field — renders as a JPasswordField with an eye-icon toggle
    // that flips between echoed (•) and plain visible text.
    public SELF passwordField(String name, int columns) {
        finalizeValidation();
        TextField tf = new TextField(name);
        tf.setColumns(columns);
        tf.setPassword(true);
        addChildToModel(tf);
        currentValidatingField = tf;
        return self();
    }

    // --- TextArea ---

    public SELF textArea(String name) {
        finalizeValidation();
        TextArea ta = new TextArea(name);
        addChildToModel(ta);
        currentValidatingField = ta;
        return self();
    }

    // text area with specific size
    public SELF textArea(String name, int rows, int cols) {
        finalizeValidation();
        TextArea ta = new TextArea(name);
        ta.setRows(rows);
        ta.setCols(cols);
        addChildToModel(ta);
        currentValidatingField = ta;
        return self();
    }

    // --- CheckBox ---

    public SELF checkBox(String text) {
        finalizeValidation();
        CheckBox cb = new CheckBox(text, text);
        addChildToModel(cb);
        return self();
    }

    // --- ComboBox ---

    public SELF comboBox(String name, String... items) {
        finalizeValidation();
        ComboBox cb = new ComboBox(name, items);
        addChildToModel(cb);
        return self();
    }

    // --- Slider ---

    public SELF slider(String name, int min, int max, int value) {
        finalizeValidation();
        Slider s = new Slider(name);
        s.setMin(min);
        s.setMax(max);
        s.setValue(value);
        addChildToModel(s);
        return self();
    }

    // --- Separator ---

    public SELF separator() {
        finalizeValidation();
        Separator sep = new Separator("sep", Separator.Orientation.HORIZONTAL);
        addChildToModel(sep);
        return self();
    }

    // --- Panel (nested container) ---

    // opens a sub-panel, call .endPanel() when done adding stuff to it
    public PanelBuilder<SELF> panel(String title) {
        finalizeValidation();
        return new PanelBuilder<>(title, self(), this::addChildToModel);
    }

    // --- Behavior (when-rule) ---

    // override in builders that support behaviors (WindowBuilder, PanelBuilder)
    protected void addBehaviorToModel(WhenRule rule) {
        throw new UnsupportedOperationException("Behaviors not supported here");
    }

    // starts a behavioral when-rule: "when <widget> changes { classify ... on ... }"
    public WhenBuilder<SELF> when(String widgetName) {
        finalizeValidation();
        return new WhenBuilder<>(widgetName, self(), this::addBehaviorToModel);
    }
}

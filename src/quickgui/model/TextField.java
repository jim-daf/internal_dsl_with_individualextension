package quickgui.model;

// Single-line text input field.
// When `password` is true, the interpreter renders a JPasswordField
// (echo character) and adds an eye-icon toggle to reveal / hide.
public class TextField extends Widget {
    private int columns = 20;
    private String defaultText = "";
    private boolean password = false;
    private ValidationBlock validation;

    public TextField(String name) {
        super(name);
    }

    public void setColumns(int cols)        { this.columns = cols; }
    public void setDefaultText(String text) { this.defaultText = text; }
    public void setPassword(boolean p)      { this.password = p; }
    public void setValidation(ValidationBlock v) {
        if (v != null) v.checkApplicability(TextField.class);
        this.validation = v;
    }

    public int             getColumns()     { return columns; }
    public String          getDefaultText() { return defaultText; }
    public boolean         isPassword()     { return password; }
    public ValidationBlock getValidation()  { return validation; }
    public boolean         hasValidation()  { return validation != null; }

    @Override
    public void accept(GUIVisitor visitor) { visitor.visit(this); }
}

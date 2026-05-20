package quickgui.model;

// Cross-field equality: this field's value must equal the current value of
// another named field. Classic use case is "confirm password".
public class MatchesFieldRule extends ValidationRule {
    private final String otherFieldName;

    public MatchesFieldRule(String otherFieldName, String message) {
        super(message);
        this.otherFieldName = otherFieldName;
    }

    public String getOtherFieldName() { return otherFieldName; }

    @Override
    public boolean validate(String value, FieldContext ctx) {
        String other = ctx.get(otherFieldName);
        if (value == null) value = "";
        if (other == null) other = "";
        return value.equals(other);
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

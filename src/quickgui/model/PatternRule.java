package quickgui.model;

import java.util.regex.Pattern;
import java.util.regex.PatternSyntaxException;

// Value must match the given regular expression.
// Applies to: TextField, TextArea
public class PatternRule extends ValidationRule {
    private final Pattern pattern;
    private final String regex;

    public PatternRule(String regex, String message) {
        super(message);
        this.regex = regex;
        try {
            this.pattern = Pattern.compile(regex);
        } catch (PatternSyntaxException e) {
            throw new IllegalArgumentException("Invalid regex pattern: " + regex, e);
        }
    }

    public String getRegex() { return regex; }

    @Override
    public boolean validate(String value) {
        return value != null && pattern.matcher(value).matches();
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType)
            || TextArea.class.isAssignableFrom(widgetType);
    }
}

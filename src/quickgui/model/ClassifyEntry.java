package quickgui.model;

import java.util.function.Predicate;

// A single classify-entry: a boolean expression mapped to a category name.
// Matches the external DSL's `ClassifyEntry: condition=Expression '->' category=Category;`
public class ClassifyEntry {
    private final Predicate<ValueContext> condition;
    private final String category;

    public ClassifyEntry(Predicate<ValueContext> condition, String category) {
        this.condition = condition;
        this.category = category;
    }

    public boolean matches(ValueContext ctx) { return condition.test(ctx); }
    public String  getCategory()             { return category; }
}

package quickgui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// Behavioral rule: "when <widget> changes, classify its (and possibly other
// sliders') values via predicate expressions and conditionally show/hide
// groups of widgets based on the resulting category."
//
// Example (expression form):
//   when "rating" changes {
//       classify {
//           ctx -> ctx.get("rating") <= 3                            -> "bad"
//           ctx -> ctx.get("rating") > 3 && ctx.get("rating") < 8    -> "neutral"
//           ctx -> ctx.get("rating") >= 8                            -> "good"
//       }
//       on "good" show { ... }
//       on "bad"  show { ... }
//   }
public class WhenRule {
    private final String targetWidget;
    private final List<ClassifyEntry> entries = new ArrayList<>();
    private final List<ConditionalGroup> conditionalGroups = new ArrayList<>();

    public WhenRule(String targetWidget) {
        this.targetWidget = targetWidget;
    }

    public void addEntry(ClassifyEntry entry) {
        entries.add(entry);
    }

    // Convenience overload: a literal numeric range on the target slider.
    // Translated into an equivalent predicate against the ValueContext.
    public void addClassification(RangeMapping mapping) {
        final int min = mapping.getMin();
        final int max = mapping.getMax();
        final String target = targetWidget;
        entries.add(new ClassifyEntry(
            ctx -> {
                int v = ctx.get(target);
                return v >= min && v <= max;
            },
            mapping.getCategory()
        ));
    }

    public void addConditionalGroup(ConditionalGroup group) {
        conditionalGroups.add(group);
    }

    public String                  getTargetWidget()      { return targetWidget; }
    public List<ClassifyEntry>     getEntries()           { return Collections.unmodifiableList(entries); }
    public List<ConditionalGroup>  getConditionalGroups() { return Collections.unmodifiableList(conditionalGroups); }

    // Returns the matching category for the current values, or null if none match.
    public String evaluate(ValueContext ctx) {
        for (ClassifyEntry e : entries) {
            if (e.matches(ctx)) return e.getCategory();
        }
        return null;
    }
}

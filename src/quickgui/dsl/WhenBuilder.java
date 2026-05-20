package quickgui.dsl;

import quickgui.model.*;
import java.util.function.Consumer;
import java.util.function.Predicate;

// Builder for "when <widget> changes { ... }" behavioral rules.
// Has classify() for mapping conditions (either literal ranges or arbitrary
// boolean expressions over named slider values) to categories, on() for
// defining what to show for each category, and endWhen() to return.
//
// Expression form (mirrors the external DSL's predicate classify):
//   .when("rating")
//       .classify(c -> c.get("rating") <= badThreshold, "bad")
//       .classify(c -> c.get("rating") > badThreshold
//                   && c.get("rating") < goodThreshold, "neutral")
//       .classify(c -> c.get("rating") >= goodThreshold, "good")
//       .on("good") ... .endOn()
//   .endWhen()
//
// Shorthand form (literal numeric range on the target slider):
//   .when("rating")
//       .classify(1, 3, "bad")
//       .classify(4, 7, "neutral")
//       .classify(8, 10, "good")
//   .endWhen()
public class WhenBuilder<P> {
    private final WhenRule rule;
    private final P parent;
    private final Consumer<WhenRule> addToParent;

    WhenBuilder(String targetWidget, P parent, Consumer<WhenRule> addToParent) {
        this.rule = new WhenRule(targetWidget);
        this.parent = parent;
        this.addToParent = addToParent;
    }

    // map a value range on the target slider to a category name
    public WhenBuilder<P> classify(int min, int max, String category) {
        rule.addClassification(new RangeMapping(min, max, category));
        return this;
    }

    // map an arbitrary boolean expression over named slider values to a category
    public WhenBuilder<P> classify(Predicate<ValueContext> condition, String category) {
        rule.addEntry(new ClassifyEntry(condition, category));
        return this;
    }

    // start defining what to show when the given category is active
    public OnBuilder<WhenBuilder<P>> on(String category) {
        return new OnBuilder<>(category, this, group -> rule.addConditionalGroup(group));
    }

    // close this when-rule and go back to the parent builder
    public P endWhen() {
        addToParent.accept(rule);
        return parent;
    }
}

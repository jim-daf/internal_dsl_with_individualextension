package quickgui.dsl;

import quickgui.model.*;
import java.util.function.Consumer;

// Builder for "on <category> show { ... }" blocks inside a when-rule.
// Inherits all widget-adding methods from ContainerBuilder, so you can
// add labels, textAreas, buttons, etc. inside the conditional group.
// Call .endOn() to go back to the WhenBuilder.
public class OnBuilder<P> extends ContainerBuilder<OnBuilder<P>> {
    private final ConditionalGroup group;
    private final P parent;
    private final Consumer<ConditionalGroup> addToParent;

    OnBuilder(String category, P parent, Consumer<ConditionalGroup> addToParent) {
        this.group = new ConditionalGroup(category);
        this.parent = parent;
        this.addToParent = addToParent;
    }

    @Override
    protected OnBuilder<P> self() { return this; }

    @Override
    protected void addChildToModel(GUIElement child) {
        group.addChild(child);
    }

    // Nested when-rules: an on-block can host its own when-rules, mirroring
    // the external DSL where OnBlock.elements can include WhenRule.
    @Override
    protected void addBehaviorToModel(WhenRule rule) {
        group.addBehavior(rule);
    }

    // close this conditional group and go back to the when-builder
    public P endOn() {
        finalizeValidation();
        addToParent.accept(group);
        return parent;
    }
}

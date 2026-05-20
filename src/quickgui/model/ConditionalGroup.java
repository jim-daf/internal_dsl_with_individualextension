package quickgui.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

// A group of widgets that should be shown only when a specific category is active.
// e.g. on "good" show { label "..." textArea "..." }
//
// May also contain nested when-rules. This is the recursive shape of the
// on-block in the external DSL: an on-block's body is an Element*, and an
// Element can itself be a WhenRule, so when-rules can nest arbitrarily deep.
public class ConditionalGroup {
    private final String category;
    private final List<GUIElement> children = new ArrayList<>();
    private final List<WhenRule> behaviors = new ArrayList<>();

    public ConditionalGroup(String category) {
        this.category = category;
    }

    public void addChild(GUIElement child) {
        children.add(child);
    }

    public void addBehavior(WhenRule rule) {
        behaviors.add(rule);
    }

    public String           getCategory()  { return category; }
    public List<GUIElement> getChildren()  { return Collections.unmodifiableList(children); }
    public List<WhenRule>   getBehaviors() { return Collections.unmodifiableList(behaviors); }
}

package quickgui.examples;

import quickgui.dsl.GUI;


// Mirrors examples/survey.qg from the external DSL.
//
// Demonstrates:
//   * "var"-style constants — the external grammar's `var x = expr` becomes
//     a plain `final int` here. Java parses these directly (the external DSL
//     models the same precedence with a left-recursive Expression ladder).
//   * Predicate-based classify — instead of `range(a, b) -> cat`, classify
//     takes a Predicate<ValueContext> so conditions can be arbitrary
//     left-recursive boolean expressions, including cross-slider references.
//   * Nested `when` inside `on` — the inner when on `recommend` lives inside
//     the outer when's `on "good"` block, mirroring the external recursion.
public class SurveyFormExample {

    public static void main(String[] args) {

        // === Variables (Java host-language stand-ins for the external `var`s) ===
        final int minRating     = -(-1);                       // unary chain        →  1
        final int maxRating     = 2 * (3 + 2);                 // mul, add, parens   → 10
        final int defaultRating = (maxRating + minRating) / 2; // ref + ref / lit    →  5
        final int badThreshold  = minRating + 2;               // ref + lit          →  3
        final int goodThreshold = maxRating - 2;               // ref - lit          →  8
        final int recommendMax  = 5;

        GUI.window("Customer Survey")
           .size(500, 600)
           .label("We value your feedback!")
           .panel("Personal Info")
               .label("Name:")
               .textField("fullName", 25)
               .label("Age Group:")
               .comboBox("ageGroup", "Under 18", "18-25", "26-40", "41-60", "60+")
           .endPanel()
           .panel("Feedback")
               .label("How would you rate our service?")
               .slider("rating", minRating, maxRating, defaultRating)
               .label("Comments:")
               .textArea("comments", 5, 40)

               // The classify block uses live boolean expressions instead of
               // static ranges. Each condition is re-evaluated on every slider
               // change via the shared ValueContext, so cross-slider references
               // (like the inner when below) work without extra wiring.
               .when("rating")
                   .classify(c -> c.get("rating") <= badThreshold,                                              "bad")
                   .classify(c -> c.get("rating") >  badThreshold && c.get("rating") <  goodThreshold,          "neutral")
                   .classify(c -> c.get("rating") >= goodThreshold && c.get("rating") <  maxRating,             "good")
                   .classify(c -> c.get("rating") == maxRating,                                                 "excellent")

                   .on("bad")
                       .label("We're sorry. What can we improve?")
                       .textArea("improveFeedback", 3, 40)
                   .endOn()

                   .on("good")
                       .label("What did you especially like?")
                       .textArea("goodFeedback", 3, 40)
                       .label("How likely are you to recommend us?")
                       .slider("recommend", 1, recommendMax, recommendMax / 2 + 1)

                       // Nested when, also predicate-driven. Conditions mix
                       // references to the inner slider and the outer one:
                       // `recommend == recommendMax && rating >= maxRating - 1`
                       // fires only when BOTH are at the top.
                       .when("recommend")
                           .classify(c -> c.get("recommend") <  recommendMax / 2 + 1,                            "low")
                           .classify(c -> c.get("recommend") == recommendMax && c.get("rating") <  maxRating - 1, "high")
                           .classify(c -> c.get("recommend") == recommendMax && c.get("rating") >= maxRating - 1, "raving")

                           .on("high")
                               .label("Glad you'd recommend us!")
                               .checkBox("Contact me about a public review")
                           .endOn()

                           .on("raving")
                               .label("You rated us 9+ AND would recommend. Would you be a case study?")
                               .checkBox("Yes, contact me about a case study")
                           .endOn()

                           .on("low")
                               .label("What stopped you from recommending us?")
                               .textArea("whyNotRecommend", 2, 40)
                           .endOn()
                       .endWhen()
                   .endOn()

                   .on("excellent")
                       .label("Perfect score! Anything we should keep doing forever?")
                       .textArea("excellentFeedback", 3, 40)
                   .endOn()
               .endWhen()
           .endPanel()
           .panel("Preferences")
               .checkBox("Subscribe to newsletter")
               .checkBox("Agree to terms and conditions")
           .endPanel()
           .button("Submit")
           .button("Clear")
           .show();
    }
}

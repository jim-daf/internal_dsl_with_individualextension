package quickgui.model;

// Read-only view of the current value of every named slider in the running
// form. Mirrors the external DSL's VarRef/Slider lookup at evaluation time:
// a classify condition like `rating <= badThreshold` becomes
//   ctx -> ctx.get("rating") <= badThreshold
// and a cross-slider condition like `recommend == recommendMax && rating < 9`
// becomes
//   ctx -> ctx.get("recommend") == recommendMax && ctx.get("rating") < 9
public interface ValueContext {
    int get(String sliderName);
}

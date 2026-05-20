package quickgui.model;

// Live read-only view of the current text in every named text input on the
// running form. Passed to cross-field validation rules so a rule can compare
// "this" field's value against the value of any other field by name:
//   passwordConfirm: ctx.get("password").equals(value)
//   phone:           ctx.get("email").isEmpty() implies value.nonEmpty
public interface FieldContext {
    String get(String fieldName);
}

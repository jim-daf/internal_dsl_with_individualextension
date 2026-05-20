package quickgui.interpreter;

import quickgui.model.Button;
import quickgui.model.CheckBox;
import quickgui.model.ComboBox;
import quickgui.model.ConditionalGroup;
import quickgui.model.EmailVerificationRule;
import quickgui.model.GUIElement;
import quickgui.model.GUIVisitor;
import quickgui.model.Label;
import quickgui.model.Layout;
import quickgui.model.LayoutType;
import quickgui.model.Panel;
import quickgui.model.Position;
import quickgui.model.Separator;
import quickgui.model.Slider;
import quickgui.model.TextArea;
import quickgui.model.TextField;
import quickgui.model.FieldContext;
import quickgui.model.Severity;
import quickgui.model.ValidationBlock;
import quickgui.model.ValidationResult;
import quickgui.model.ValidationRule;
import quickgui.model.ValueContext;
import quickgui.model.WhenRule;
import quickgui.model.Widget;
import quickgui.model.Window;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import java.awt.*;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

// This is the interpreter. It takes our model and turns it into actual Swing components.
// Uses the visitor pattern to go through each element in the tree.
public class SwingInterpreter implements GUIVisitor {

    // holds the last Swing component we built (visitor sets this)
    private JComponent currentComponent;

    // maps widget names to their Swing components (used by behavioral rules)
    private final Map<String, JComponent> componentRegistry = new HashMap<>();

    // Live read-only view of every registered slider's current value. Passed
    // to predicate-based classify entries so cross-slider expressions like
    // `recommend == recommendMax && rating < maxRating - 1` work.
    private final ValueContext valueContext = name -> {
        JComponent c = componentRegistry.get(name);
        return c instanceof JSlider ? ((JSlider) c).getValue() : 0;
    };

    // Re-evaluators registered by each when-rule. Every slider change runs
    // all of them so cross-slider classify conditions stay consistent.
    private final List<Runnable> whenRuleEvaluators = new ArrayList<>();

    // --- Validation state tracking ---
    // Tracks which validated fields currently have no ERROR-severity failures
    // (warnings do not count as invalid).
    private final Map<String, Boolean> validFields = new HashMap<>();
    // Buttons with enableWhenValid that need to be re-evaluated
    private final List<JButton> enableWhenValidButtons = new ArrayList<>();

    // Live read-only view of every named text field/area's current text. Lets
    // cross-field rules (matchesField, requiredWhen, crossField) reference
    // other fields' values at evaluation time.
    private final FieldContext fieldContext = name -> {
        JComponent c = componentRegistry.get(name);
        if (c instanceof javax.swing.text.JTextComponent) {
            return ((javax.swing.text.JTextComponent) c).getText();
        }
        return "";
    };

    // Validators registered per validated field. Any text change in any field
    // re-runs every entry, so cross-field rules stay consistent.
    private final List<Runnable> fieldValidators = new ArrayList<>();

    // Main method - takes a Window model and creates the actual JFrame.
    // If the user didn't set a specific layout, we try to figure out a
    // good layout automatically (labels go to the top, buttons to the bottom, etc.)
    public void interpret(Window window) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame(window.getTitle());
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setSize(window.getWidth(), window.getHeight());

            if (window.getLayout() == Layout.VERTICAL
                    && hasNoExplicitPositions(window.getPositions())) {
                applyAutoWindowLayout(frame, window);
            } else {
                frame.setLayout(createLayout(window.getLayout()));
                addChildren(frame.getContentPane(), window.getChildren(),
                            window.getPositions(), window.getLayout());
            }

            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    // --- visitor methods (one for each widget type) ---

    @Override
    public void visit(Window window) {
        // nothing here, window is handled in interpret()
    }

    @Override
    public void visit(Panel panel) {
        List<GUIElement> children = panel.getChildren();
        JPanel jp;

        if (panel.getLayout() == Layout.VERTICAL) {
            // try to pick the best layout based on what's inside the panel
            if (isFormLike(children)) {
                jp = buildFormPanel(children);
            } else if (isToolbarLike(children)) {
                jp = buildToolbarPanel(children);
            } else if (isStatusBarLike(children)) {
                jp = buildStatusBarPanel(children);
            } else {
                jp = new JPanel(createLayout(panel.getLayout()));
                addChildren(jp, children, panel.getPositions(), panel.getLayout());
            }
        } else {
            jp = new JPanel(createLayout(panel.getLayout()));
            addChildren(jp, children, panel.getPositions(), panel.getLayout());
        }

        // If the panel has behavioral rules, wrap content with conditional groups
        if (!panel.getBehaviors().isEmpty()) {
            JPanel wrapper = new JPanel();
            wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
            jp.setAlignmentX(Component.LEFT_ALIGNMENT);
            wrapper.add(jp);

            for (WhenRule rule : panel.getBehaviors()) {
                buildConditionalGroups(wrapper, rule);
            }

            if (panel.getBorderTitle() != null) {
                wrapper.setBorder(BorderFactory.createTitledBorder(
                    BorderFactory.createEtchedBorder(), panel.getBorderTitle()));
            }
            currentComponent = wrapper;
        } else {
            if (panel.getBorderTitle() != null) {
                jp.setBorder(BorderFactory.createTitledBorder(
                    BorderFactory.createEtchedBorder(), panel.getBorderTitle()));
            }
            currentComponent = jp;
        }
    }

    @Override
    public void visit(Label label) {
        JLabel jl = new JLabel(label.getText());
        applyTooltip(jl, label);
        currentComponent = jl;
    }

    @Override
    public void visit(Button button) {
        JButton jb = new JButton(button.getLabel());
        if (button.getAction() != null) {
            jb.addActionListener(e -> button.getAction().run());
        }
        if (button.isEnableWhenValid()) {
            jb.setEnabled(false); // starts disabled
            enableWhenValidButtons.add(jb);
            updateEnableWhenValid(); // evaluate initial state
        }
        applyTooltip(jb, button);
        currentComponent = jb;
    }

    @Override
    public void visit(TextField textField) {
        // For password fields, the actual input is a JPasswordField paired
        // with an eye-icon toggle that flips the echoChar. JPasswordField
        // extends JTextField, so the rest of the wiring (validation listener,
        // border colouring, component registry) is unchanged.
        JTextField jtf;
        JComponent inputComponent;
        if (textField.isPassword()) {
            JPasswordField pwd = new JPasswordField(textField.getDefaultText(),
                                                     textField.getColumns());
            inputComponent = buildPasswordRow(pwd);
            jtf = pwd;
        } else {
            jtf = new JTextField(textField.getDefaultText(), textField.getColumns());
            inputComponent = jtf;
        }
        applyTooltip(jtf, textField);
        componentRegistry.put(textField.getName(), jtf);

        if (textField.hasValidation()) {
            validFields.put(textField.getName(), false);
            JPanel wrapper = new JPanel();
            wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
            inputComponent.setAlignmentX(Component.LEFT_ALIGNMENT);
            wrapper.add(inputComponent);

            JLabel errorLabel = new JLabel(" ");
            errorLabel.setForeground(Color.RED);
            errorLabel.setFont(errorLabel.getFont().deriveFont(Font.ITALIC, 10f));
            errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            wrapper.add(errorLabel);

            ValidationBlock validation = textField.getValidation();
            attachValidationListener(jtf, errorLabel, textField.getName(), validation);
            attachEmailVerificationUI(wrapper, jtf, validation);
            currentComponent = wrapper;
        } else {
            currentComponent = inputComponent;
        }
    }

    // Wraps a JPasswordField in a horizontal row alongside a small toggle
    // button that flips the echo character. Default echo is the bullet (•);
    // pressing the eye reveals the plain text and shows a crossed-out eye.
    private JPanel buildPasswordRow(JPasswordField pwd) {
        char defaultEcho = pwd.getEchoChar();
        if (defaultEcho == 0) defaultEcho = '•';  // • bullet
        pwd.setEchoChar(defaultEcho);

        final char echoChar = defaultEcho;
        JButton toggle = new JButton("👁");  // 👁 eye
        toggle.setMargin(new Insets(0, 6, 0, 6));
        toggle.setFocusable(false);
        toggle.setToolTipText("Show password");

        toggle.addActionListener(e -> {
            if (pwd.getEchoChar() == 0) {
                pwd.setEchoChar(echoChar);
                toggle.setText("👁");        // 👁
                toggle.setToolTipText("Show password");
            } else {
                pwd.setEchoChar((char) 0);
                toggle.setText("🚫");        // 🚫
                toggle.setToolTipText("Hide password");
            }
        });

        JPanel row = new JPanel();
        row.setLayout(new BoxLayout(row, BoxLayout.X_AXIS));
        row.add(pwd);
        row.add(javax.swing.Box.createHorizontalStrut(4));
        row.add(toggle);
        return row;
    }

    @Override
    public void visit(TextArea textArea) {
        JTextArea jta = new JTextArea(textArea.getDefaultText(),
                                       textArea.getRows(), textArea.getCols());
        jta.setLineWrap(true);
        jta.setWrapStyleWord(true);
        applyTooltip(jta, textArea);

        JComponent wrapped;
        if (textArea.isScrollable()) {
            wrapped = new JScrollPane(jta);
        } else {
            wrapped = jta;
        }

        if (textArea.hasValidation()) {
            validFields.put(textArea.getName(), false);
            JPanel wrapper = new JPanel();
            wrapper.setLayout(new BoxLayout(wrapper, BoxLayout.Y_AXIS));
            wrapped.setAlignmentX(Component.LEFT_ALIGNMENT);
            wrapper.add(wrapped);

            JLabel errorLabel = new JLabel(" ");
            errorLabel.setForeground(Color.RED);
            errorLabel.setFont(errorLabel.getFont().deriveFont(Font.ITALIC, 10f));
            errorLabel.setAlignmentX(Component.LEFT_ALIGNMENT);
            wrapper.add(errorLabel);

            ValidationBlock validation = textArea.getValidation();
            attachValidationListener(jta, errorLabel, textArea.getName(), validation);
            currentComponent = wrapper;
        } else {
            currentComponent = wrapped;
        }
    }

    @Override
    public void visit(CheckBox checkBox) {
        JCheckBox jcb = new JCheckBox(checkBox.getLabel(), checkBox.isSelected());
        applyTooltip(jcb, checkBox);
        currentComponent = jcb;
    }

    @Override
    public void visit(ComboBox comboBox) {
        JComboBox<String> jcb = new JComboBox<>(comboBox.getItems().toArray(new String[0]));
        jcb.setSelectedIndex(comboBox.getSelectedIndex());
        applyTooltip(jcb, comboBox);
        currentComponent = jcb;
    }

    @Override
    public void visit(Slider slider) {
        JSlider js = new JSlider(slider.getMin(), slider.getMax(), slider.getValue());
        if (slider.isShowTicks()) {
            js.setMajorTickSpacing(slider.getMajorTickSpacing());
            js.setPaintTicks(true);
            js.setPaintLabels(true);
        }
        applyTooltip(js, slider);
        componentRegistry.put(slider.getName(), js);
        // Any slider change runs every registered when-rule evaluator so
        // cross-slider classify expressions stay in sync.
        js.addChangeListener(e -> {
            for (Runnable r : whenRuleEvaluators) r.run();
        });
        currentComponent = js;
    }

    @Override
    public void visit(Separator separator) {
        int orientation = (separator.getOrientation() == Separator.Orientation.HORIZONTAL)
                          ? SwingConstants.HORIZONTAL : SwingConstants.VERTICAL;
        currentComponent = new JSeparator(orientation);
    }

    // --- auto-layout logic ---

    // checks if user set any positions manually
    private boolean hasNoExplicitPositions(List<Position> positions) {
        for (Position p : positions) {
            if (p != null) return false;
        }
        return true;
    }

    // Figures out the layout automatically for a window:
    // - labels at the start go to the top (NORTH)
    // - buttons at the end go to the bottom (SOUTH)
    // - everything in between goes to CENTER
    private void applyAutoWindowLayout(JFrame frame, Window window) {
        List<GUIElement> children = window.getChildren();

        // split children into header (labels), center (panels etc), footer (buttons)
        int headerEnd = 0;
        while (headerEnd < children.size()
                && children.get(headerEnd) instanceof Label) {
            headerEnd++;
        }

        int footerStart = children.size();
        while (footerStart > headerEnd
                && children.get(footerStart - 1) instanceof Button) {
            footerStart--;
        }

        List<GUIElement> header = children.subList(0, headerEnd);
        List<GUIElement> center = children.subList(headerEnd, footerStart);
        List<GUIElement> footer = children.subList(footerStart, children.size());

        frame.setLayout(new BorderLayout(5, 5));
        Container pane = frame.getContentPane();
        if (pane instanceof JComponent) {
            ((JComponent) pane).setBorder(
                BorderFactory.createEmptyBorder(10, 10, 10, 10));
        }

        // top: header labels (bold)
        if (!header.isEmpty()) {
            JPanel hp = new JPanel(new GridLayout(header.size(), 1, 0, 2));
            for (GUIElement el : header) {
                el.accept(this);
                currentComponent.setFont(
                    currentComponent.getFont().deriveFont(Font.BOLD, 14f));
                hp.add(currentComponent);
            }
            pane.add(hp, BorderLayout.NORTH);
        }

        // bottom: buttons in a centered row
        if (!footer.isEmpty()) {
            JPanel fp = new JPanel(new FlowLayout(FlowLayout.CENTER, 10, 5));
            for (GUIElement el : footer) {
                el.accept(this);
                fp.add(currentComponent);
            }
            pane.add(fp, BorderLayout.SOUTH);
        }

        // middle: everything else
        if (!center.isEmpty()) {
            buildCenterRegion(pane, center);
        }
    }

    // Builds the center area of the window.
    // If there's a TextArea, it gets the most space (goes in BorderLayout.CENTER
    // of a nested panel). Otherwise the panels are stacked at their preferred
    // height and the whole stack is wrapped in a JScrollPane so tall forms
    // scroll rather than clip when the window is smaller than the content.
    private void buildCenterRegion(Container pane, List<GUIElement> center) {
        if (center.size() == 1) {
            center.get(0).accept(this);
            pane.add(wrapInScroll(currentComponent), BorderLayout.CENTER);
            return;
        }

        // look for a TextArea (it should get the most room)
        int taIndex = -1;
        for (int i = 0; i < center.size(); i++) {
            if (center.get(i) instanceof TextArea) {
                taIndex = i;
                break;
            }
        }

        if (taIndex >= 0) {
            // TextArea path: the JTextArea already lives inside its own
            // JScrollPane (visit(TextArea)), so we keep BorderLayout here.
            JPanel cp = new JPanel(new BorderLayout(5, 5));

            if (taIndex > 0) {
                JPanel top = new JPanel(new GridLayout(taIndex, 1, 0, 2));
                for (int i = 0; i < taIndex; i++) {
                    center.get(i).accept(this);
                    top.add(currentComponent);
                }
                cp.add(top, BorderLayout.NORTH);
            }

            center.get(taIndex).accept(this);
            cp.add(currentComponent, BorderLayout.CENTER);

            int afterCount = center.size() - taIndex - 1;
            if (afterCount > 0) {
                JPanel bottom = new JPanel(new GridLayout(afterCount, 1, 0, 2));
                for (int i = taIndex + 1; i < center.size(); i++) {
                    center.get(i).accept(this);
                    bottom.add(currentComponent);
                }
                cp.add(bottom, BorderLayout.SOUTH);
            }

            pane.add(cp, BorderLayout.CENTER);
        } else {
            // No text area: stack at preferred height (NOT GridLayout — that
            // would force every panel to the tallest panel's height, hiding
            // content) and let the JScrollPane handle overflow.
            JPanel cp = new JPanel();
            cp.setLayout(new BoxLayout(cp, BoxLayout.Y_AXIS));
            for (GUIElement el : center) {
                el.accept(this);
                currentComponent.setAlignmentX(Component.LEFT_ALIGNMENT);
                cp.add(currentComponent);
                cp.add(Box.createVerticalStrut(5));
            }
            pane.add(wrapInScroll(cp), BorderLayout.CENTER);
        }
    }

    // Wraps a component in a JScrollPane with sensible defaults: vertical
    // scrollbar on demand, horizontal never, and a faster mouse-wheel step.
    private static JScrollPane wrapInScroll(JComponent comp) {
        JScrollPane sp = new JScrollPane(comp,
            ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED,
            ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.setBorder(BorderFactory.createEmptyBorder());
        sp.getVerticalScrollBar().setUnitIncrement(16);
        return sp;
    }

    // --- figuring out what kind of panel we're dealing with ---

    // a panel is "form-like" if it has label + input pairs (like Username: [____])
    private boolean isFormLike(List<GUIElement> children) {
        for (int i = 0; i < children.size() - 1; i++) {
            if (children.get(i) instanceof Label && isInputWidget(children.get(i + 1))) {
                return true;
            }
        }
        return false;
    }

    // checks if something is an input widget
    private boolean isInputWidget(GUIElement el) {
        return el instanceof TextField || el instanceof TextArea
            || el instanceof ComboBox  || el instanceof Slider
            || el instanceof CheckBox;
    }

    // toolbar = only buttons, separators, combos
    private boolean isToolbarLike(List<GUIElement> children) {
        if (children.isEmpty()) return false;
        for (GUIElement el : children) {
            if (!(el instanceof Button || el instanceof Separator
                    || el instanceof ComboBox)) {
                return false;
            }
        }
        return true;
    }

    // status bar = just labels
    private boolean isStatusBarLike(List<GUIElement> children) {
        if (children.isEmpty()) return false;
        for (GUIElement el : children) {
            if (!(el instanceof Label)) return false;
        }
        return true;
    }

    // --- building specific panel types ---

    // pairs up labels with their input fields into a 2-column grid
    // e.g. "Username:" | [text field]
    //      "Password:" | [text field]
    //      (empty)     | [checkbox]
    private JPanel buildFormPanel(List<GUIElement> children) {
        List<GUIElement[]> rows = new ArrayList<>();
        int i = 0;
        while (i < children.size()) {
            if (children.get(i) instanceof Label
                    && i + 1 < children.size()
                    && isInputWidget(children.get(i + 1))) {
                rows.add(new GUIElement[]{children.get(i), children.get(i + 1)});
                i += 2;
            } else if (children.get(i) instanceof Label) {
                rows.add(new GUIElement[]{children.get(i), null});
                i++;
            } else {
                rows.add(new GUIElement[]{null, children.get(i)});
                i++;
            }
        }

        // GridBagLayout instead of GridLayout: each row sizes to its content's
        // preferred height, so a validated email field with extra Send/Verify
        // rows underneath it does not get clipped to the height of the other
        // rows. The label column is fixed-width; the input column stretches.
        JPanel jp = new JPanel(new GridBagLayout());
        GridBagConstraints labelGbc = new GridBagConstraints();
        labelGbc.gridx     = 0;
        labelGbc.anchor    = GridBagConstraints.NORTHWEST;
        labelGbc.insets    = new Insets(2, 5, 2, 5);
        labelGbc.fill      = GridBagConstraints.HORIZONTAL;

        GridBagConstraints inputGbc = new GridBagConstraints();
        inputGbc.gridx     = 1;
        inputGbc.anchor    = GridBagConstraints.WEST;
        inputGbc.insets    = new Insets(2, 0, 2, 5);
        inputGbc.fill      = GridBagConstraints.HORIZONTAL;
        inputGbc.weightx   = 1.0;

        for (int rowIndex = 0; rowIndex < rows.size(); rowIndex++) {
            GUIElement[] row = rows.get(rowIndex);
            labelGbc.gridy = rowIndex;
            inputGbc.gridy = rowIndex;

            if (row[0] != null) {
                row[0].accept(this);
                jp.add(currentComponent, labelGbc);
            } else {
                jp.add(new JLabel(), labelGbc);
            }
            if (row[1] != null) {
                row[1].accept(this);
                jp.add(currentComponent, inputGbc);
            } else {
                jp.add(new JLabel(), inputGbc);
            }
        }
        return jp;
    }

    // toolbar-style: everything in a horizontal row
    private JPanel buildToolbarPanel(List<GUIElement> children) {
        JPanel jp = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 2));
        for (GUIElement el : children) {
            el.accept(this);
            jp.add(currentComponent);
        }
        return jp;
    }

    // status bar: labels in a row with some spacing
    private JPanel buildStatusBarPanel(List<GUIElement> children) {
        JPanel jp = new JPanel(new FlowLayout(FlowLayout.LEFT, 15, 2));
        for (GUIElement el : children) {
            el.accept(this);
            jp.add(currentComponent);
        }
        return jp;
    }

    // --- utility methods ---

    // Builds conditional group panels for a behavioral when-rule and registers
    // a re-evaluator. Every slider in the form re-runs every evaluator on
    // change (see visit(Slider)), so classify expressions that reference
    // multiple sliders stay consistent. Conditional groups may host nested
    // when-rules; those are wired up recursively.
    private void buildConditionalGroups(JPanel wrapper, WhenRule rule) {
        Map<String, JPanel> groupPanels = new HashMap<>();

        for (ConditionalGroup group : rule.getConditionalGroups()) {
            JPanel gp = new JPanel();
            gp.setLayout(new BoxLayout(gp, BoxLayout.Y_AXIS));
            gp.setAlignmentX(Component.LEFT_ALIGNMENT);

            for (GUIElement child : group.getChildren()) {
                child.accept(this);
                JComponent comp = currentComponent;
                comp.setAlignmentX(Component.LEFT_ALIGNMENT);
                gp.add(comp);
            }

            for (WhenRule nested : group.getBehaviors()) {
                buildConditionalGroups(gp, nested);
            }

            gp.setVisible(false);
            groupPanels.put(group.getCategory(), gp);
            wrapper.add(gp);
        }

        Runnable evaluator = () -> {
            String category = rule.evaluate(valueContext);
            for (Map.Entry<String, JPanel> entry : groupPanels.entrySet()) {
                entry.getValue().setVisible(entry.getKey().equals(category));
            }
            wrapper.revalidate();
            wrapper.repaint();
        };
        whenRuleEvaluators.add(evaluator);
        evaluator.run();
    }

    private void addChildren(Container parent, List<GUIElement> children,
                              List<Position> positions, Layout layout) {
        for (int i = 0; i < children.size(); i++) {
            GUIElement child = children.get(i);
            Position   pos   = positions.get(i);

            child.accept(this); // this sets currentComponent
            JComponent comp = currentComponent;

            if (layout.getType() == LayoutType.BORDER && pos != null) {
                parent.add(comp, toBorderConstraint(pos));
            } else {
                parent.add(comp);
            }
        }
    }

    // converts our Layout model to an actual Swing LayoutManager
    private LayoutManager createLayout(Layout spec) {
        switch (spec.getType()) {
            case FLOW:
                return new FlowLayout(FlowLayout.LEFT, spec.getHgap(), spec.getVgap());
            case GRID:
                return new GridLayout(spec.getRows(), spec.getCols(),
                                      spec.getHgap(), spec.getVgap());
            case BORDER:
                return new BorderLayout(spec.getHgap(), spec.getVgap());
            case VERTICAL:
                return new GridLayout(0, 1, spec.getHgap(), spec.getVgap());
            case HORIZONTAL:
                return new GridLayout(1, 0, spec.getHgap(), spec.getVgap());
            default:
                return new FlowLayout();
        }
    }

    // maps Position enum to BorderLayout constraint strings
    private String toBorderConstraint(Position pos) {
        switch (pos) {
            case NORTH:  return BorderLayout.NORTH;
            case SOUTH:  return BorderLayout.SOUTH;
            case EAST:   return BorderLayout.EAST;
            case WEST:   return BorderLayout.WEST;
            case CENTER: return BorderLayout.CENTER;
            default:     return BorderLayout.CENTER;
        }
    }

    // sets tooltip if the widget has one
    private void applyTooltip(JComponent comp, Widget widget) {
        if (widget.getTooltip() != null) {
            comp.setToolTipText(widget.getTooltip());
        }
    }

    // --- Validation runtime support ---

    // Attaches a DocumentListener to a text component. On every keystroke,
    // ALL registered field validators re-run — this is what makes cross-field
    // rules (matchesField, crossField, requiredWhen) work: typing in "password"
    // re-evaluates "passwordConfirm" without it needing its own change event.
    //
    // The per-field validator collects every failing rule, sorts by severity
    // (errors first, then warnings), and renders the messages as HTML in the
    // error label. ERROR severity flags the field invalid; WARNING does not.
    private void attachValidationListener(javax.swing.text.JTextComponent textComp,
                                           JLabel errorLabel, String fieldName,
                                           ValidationBlock validation) {
        final javax.swing.border.Border defaultBorder = textComp.getBorder();

        Runnable doValidate = () -> {
            String val = textComp.getText();
            List<ValidationResult> results = validation.validateAll(val, fieldContext);
            renderValidationResults(textComp, errorLabel, defaultBorder, results);
            validFields.put(fieldName, !ValidationBlock.hasError(results));
        };

        fieldValidators.add(doValidate);

        textComp.getDocument().addDocumentListener(new DocumentListener() {
            @Override public void insertUpdate(DocumentEvent e)  { runAllValidators(); }
            @Override public void removeUpdate(DocumentEvent e)  { runAllValidators(); }
            @Override public void changedUpdate(DocumentEvent e) { runAllValidators(); }
        });
    }

    // Any text change re-runs every field validator, then re-evaluates which
    // buttons should be enabled.
    private void runAllValidators() {
        for (Runnable r : fieldValidators) r.run();
        updateEnableWhenValid();
    }

    // Paints the error label and border based on the worst severity found.
    //  - any ERROR failure  → red border + red HTML messages (errors first)
    //  - only WARNING(s)    → orange border + orange messages
    //  - nothing failed     → default border, blank label
    private void renderValidationResults(javax.swing.text.JTextComponent textComp,
                                          JLabel errorLabel,
                                          javax.swing.border.Border defaultBorder,
                                          List<ValidationResult> results) {
        if (results.isEmpty()) {
            errorLabel.setText(" ");
            textComp.setBorder(defaultBorder);
            return;
        }

        boolean anyError = ValidationBlock.hasError(results);
        Color borderColor = anyError ? Color.RED : new Color(0xCC, 0x77, 0x00);
        textComp.setBorder(BorderFactory.createLineBorder(borderColor));

        StringBuilder html = new StringBuilder("<html>");
        boolean first = true;
        // Errors first, then warnings — visual priority follows blocking power.
        for (Severity s : new Severity[] { Severity.ERROR, Severity.WARNING }) {
            String color = (s == Severity.ERROR) ? "#CC0000" : "#CC7700";
            String prefix = (s == Severity.ERROR) ? "" : "(warning) ";
            for (ValidationResult r : results) {
                if (r.getSeverity() != s) continue;
                if (!first) html.append("<br>");
                html.append("<span style='color:").append(color).append(";'>")
                    .append(prefix).append(escapeHtml(r.getMessage())).append("</span>");
                first = false;
            }
        }
        html.append("</html>");
        errorLabel.setText(html.toString());
    }

    private static String escapeHtml(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // If the field's validation block contains an EmailVerificationRule,
    // inject the Send-code / Verify UI under the field. The rule itself is a
    // normal ValidationRule (validate() returns true only when VERIFIED) — this
    // method just provides the controls that advance its state machine.
    private void attachEmailVerificationUI(JPanel wrapper, JTextField emailField,
                                            ValidationBlock validation) {
        EmailVerificationRule verifyRule = null;
        for (ValidationRule r : validation.getRules()) {
            if (r instanceof EmailVerificationRule) {
                verifyRule = (EmailVerificationRule) r;
                break;
            }
        }
        if (verifyRule == null) return;
        final EmailVerificationRule rule = verifyRule;

        JPanel sendRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        sendRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        JButton sendBtn = new JButton("Send verification code");
        JLabel status = new JLabel("Not verified");
        status.setForeground(Color.GRAY);
        status.setFont(status.getFont().deriveFont(Font.ITALIC, 11f));
        sendRow.add(sendBtn);
        sendRow.add(status);

        JPanel verifyRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        verifyRow.setAlignmentX(Component.LEFT_ALIGNMENT);
        verifyRow.add(new JLabel("Code:"));
        JTextField codeField = new JTextField(6);
        JButton verifyBtn = new JButton("Verify");
        verifyRow.add(codeField);
        verifyRow.add(verifyBtn);
        verifyRow.setVisible(false);

        sendBtn.addActionListener(e -> {
            String email = emailField.getText().trim();
            if (email.isEmpty() || !email.matches("^[\\w.+-]+@[\\w.-]+\\.[a-zA-Z]{2,}$")) {
                status.setText("Enter a valid email first");
                status.setForeground(Color.RED);
                return;
            }
            String code = rule.prepareCode();
            status.setText("Sending...");
            status.setForeground(Color.GRAY);
            sendBtn.setEnabled(false);

            // Send on a background thread so the UI does not freeze if the
            // EmailSender blocks on network I/O.
            new Thread(() -> {
                try {
                    rule.getSender().send(
                        email,
                        "Your verification code",
                        "Your verification code is: " + code);
                    SwingUtilities.invokeLater(() -> {
                        status.setText("Code sent to " + email);
                        status.setForeground(new Color(0x00, 0x77, 0x00));
                        verifyRow.setVisible(true);
                        sendBtn.setText("Resend code");
                        sendBtn.setEnabled(true);
                        wrapper.revalidate();
                        wrapper.repaint();
                    });
                } catch (Exception ex) {
                    SwingUtilities.invokeLater(() -> {
                        status.setText("Send failed: " + ex.getMessage());
                        status.setForeground(Color.RED);
                        sendBtn.setEnabled(true);
                    });
                }
            }, "email-verify-send").start();
        });

        verifyBtn.addActionListener(e -> {
            String userCode = codeField.getText();
            String email = emailField.getText().trim();
            if (rule.tryVerify(userCode, email)) {
                status.setText("Verified");
                status.setForeground(new Color(0x00, 0x77, 0x00));
                verifyRow.setVisible(false);
                wrapper.revalidate();
                wrapper.repaint();
                // The rule now passes; refresh every field so enableWhenValid
                // buttons can re-evaluate.
                runAllValidators();
            } else {
                status.setText("Code mismatch");
                status.setForeground(Color.RED);
            }
        });

        wrapper.add(sendRow);
        wrapper.add(verifyRow);
    }

    // Re-evaluates whether all validated fields are error-free, and
    // enables/disables every enableWhenValid button accordingly.
    // Warnings never block submission.
    private void updateEnableWhenValid() {
        boolean allValid = !validFields.isEmpty()
            && !validFields.containsValue(false);
        for (JButton btn : enableWhenValidButtons) {
            btn.setEnabled(allValid);
        }
    }
}

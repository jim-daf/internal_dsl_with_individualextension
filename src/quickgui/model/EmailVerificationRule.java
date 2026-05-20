package quickgui.model;

import java.security.SecureRandom;

// Stateful rule: passes only after the user has proven control of the typed
// email address by entering the 6-digit code we e-mailed them.
//
// State machine (advanced by the interpreter wiring the Send / Verify buttons):
//   NOT_SENT  --prepareCode + sender.send-->  CODE_SENT
//   CODE_SENT --tryVerify(matching code)-->   VERIFIED (and verifiedEmail = current value)
//
// validate() returns true only while the current field value matches the
// most recently verified email — typing a new address silently invalidates
// the verification, forcing a fresh round.
public class EmailVerificationRule extends ValidationRule {

    public enum State { NOT_SENT, CODE_SENT, VERIFIED }

    private static final SecureRandom RNG = new SecureRandom();

    private final EmailSender sender;

    private State  state         = State.NOT_SENT;
    private String pendingCode   = null;
    private String verifiedEmail = null;

    public EmailVerificationRule(EmailSender sender, String message) {
        super(message);
        this.sender = sender;
    }

    public EmailSender getSender() { return sender; }
    public State       getState()  { return state; }

    // Generates a fresh 6-digit code, stores it, and returns it so the caller
    // can hand it to the EmailSender. Resets state from any previous round.
    public String prepareCode() {
        this.pendingCode = String.format("%06d", RNG.nextInt(1_000_000));
        this.state = State.CODE_SENT;
        return pendingCode;
    }

    // Checks the user-entered code against the pending one. On success, the
    // current email value is recorded so subsequent validate() calls pass.
    public boolean tryVerify(String userCode, String currentEmail) {
        if (state == State.CODE_SENT
                && pendingCode != null
                && pendingCode.equals(userCode == null ? "" : userCode.trim())) {
            this.verifiedEmail = currentEmail;
            this.state = State.VERIFIED;
            return true;
        }
        return false;
    }

    @Override
    public boolean validate(String value, FieldContext ctx) {
        return state == State.VERIFIED
            && verifiedEmail != null
            && verifiedEmail.equals(value);
    }

    @Override
    public boolean appliesTo(Class<? extends Widget> widgetType) {
        return TextField.class.isAssignableFrom(widgetType);
    }
}

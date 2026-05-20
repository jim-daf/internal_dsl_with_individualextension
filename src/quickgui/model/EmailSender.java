package quickgui.model;

// Pluggable mail-sender used by EmailVerificationRule. The DSL stays decoupled
// from any specific mail provider — supply a real SMTP / SendGrid / SES-backed
// implementation in production, or the bundled ConsoleEmailSender for demos.
public interface EmailSender {
    void send(String to, String subject, String body) throws Exception;
}

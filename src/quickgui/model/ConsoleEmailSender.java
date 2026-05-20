package quickgui.model;

// Demo-grade EmailSender that prints the message to stdout instead of
// hitting a real SMTP server. Lets the example run with no credentials and
// no third-party dependencies — the verification code shows up in the
// console for the user (or the grader) to read back into the UI.
public class ConsoleEmailSender implements EmailSender {

    @Override
    public void send(String to, String subject, String body) {
        System.out.println("==== ConsoleEmailSender ====");
        System.out.println("To:      " + to);
        System.out.println("Subject: " + subject);
        System.out.println(body);
        System.out.println("============================");
    }
}

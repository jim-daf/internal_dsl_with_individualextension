package quickgui.model;

import javax.net.ssl.SSLSocketFactory;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.PrintWriter;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.Base64;

// Real SMTP-over-SSL sender — JDK only, no JavaMail / Jakarta Mail required.
// Configure with credentials from your provider (e.g. Gmail App Password,
// SendGrid SMTP relay, your university's smarthost) and pass an instance
// into .verifyEmail(...) to actually deliver verification mail.
//
// For Gmail specifically:
//   1. Enable 2-factor authentication on the sending account.
//   2. Generate an App Password at https://myaccount.google.com/apppasswords
//   3. Use:  SmtpEmailSender.gmail("you@gmail.com", "<app password>")
//
// This implementation speaks implicit-TLS SMTP (port 465). It supports
// AUTH LOGIN with base64-encoded credentials and a single recipient per
// message — plenty for verification codes.
public class SmtpEmailSender implements EmailSender {

    private final String host;
    private final int    port;
    private final String username;
    private final String password;
    private final String fromAddress;

    public SmtpEmailSender(String host, int port,
                           String username, String password,
                           String fromAddress) {
        this.host        = host;
        this.port        = port;
        this.username    = username;
        this.password    = password;
        this.fromAddress = fromAddress;
    }

    // Convenience preset for Gmail (uses your account as both username and From).
    public static SmtpEmailSender gmail(String gmailAddress, String appPassword) {
        return new SmtpEmailSender("smtp.gmail.com", 465,
                                    gmailAddress, appPassword, gmailAddress);
    }

    @Override
    public void send(String to, String subject, String body) throws IOException {
        SSLSocketFactory factory = (SSLSocketFactory) SSLSocketFactory.getDefault();
        try (Socket socket = factory.createSocket(host, port);
             BufferedReader in = new BufferedReader(
                 new InputStreamReader(socket.getInputStream(), StandardCharsets.UTF_8));
             PrintWriter out = new PrintWriter(
                 new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.UTF_8),
                 false)) {

            expect(in, "220");
            send(out, "EHLO localhost");
            drainTo(in, "250 ");

            send(out, "AUTH LOGIN");
            expect(in, "334");
            send(out, Base64.getEncoder().encodeToString(username.getBytes(StandardCharsets.UTF_8)));
            expect(in, "334");
            send(out, Base64.getEncoder().encodeToString(password.getBytes(StandardCharsets.UTF_8)));
            expect(in, "235");

            send(out, "MAIL FROM:<" + fromAddress + ">");
            expect(in, "250");
            send(out, "RCPT TO:<" + to + ">");
            expect(in, "250");
            send(out, "DATA");
            expect(in, "354");

            // RFC 5322 headers + body, dot-stuffed and terminated with <CRLF>.<CRLF>.
            out.print("From: " + fromAddress + "\r\n");
            out.print("To: " + to + "\r\n");
            out.print("Subject: " + subject + "\r\n");
            out.print("MIME-Version: 1.0\r\n");
            out.print("Content-Type: text/plain; charset=UTF-8\r\n");
            out.print("\r\n");
            for (String line : body.split("\n", -1)) {
                if (line.startsWith(".")) line = "." + line;  // dot-stuffing
                out.print(line + "\r\n");
            }
            out.print(".\r\n");
            out.flush();
            expect(in, "250");

            send(out, "QUIT");
        }
    }

    private static void send(PrintWriter out, String line) {
        out.print(line + "\r\n");
        out.flush();
    }

    private static void expect(BufferedReader in, String expectedPrefix) throws IOException {
        String line = in.readLine();
        if (line == null || !line.startsWith(expectedPrefix)) {
            throw new IOException("SMTP: expected '" + expectedPrefix
                                  + "' but got: " + line);
        }
    }

    // Reads multi-line responses (e.g. "250-FEATURE\r\n... 250 OK") until the
    // line starting with the terminal prefix (a space after the code).
    private static void drainTo(BufferedReader in, String terminalPrefix) throws IOException {
        String line;
        while ((line = in.readLine()) != null) {
            if (line.startsWith(terminalPrefix)) return;
        }
        throw new IOException("SMTP: connection closed before reaching " + terminalPrefix);
    }
}

package quickgui.examples;

import quickgui.dsl.GUI;
import quickgui.model.ConsoleEmailSender;
import quickgui.model.EmailSender;
import quickgui.model.SmtpEmailSender;

// Registration form that exercises every feature of the validation extension.
//
// Original layer (single-field rules):
//   required / minLength / maxLength / pattern / email / numeric / range /
//   external(Predicate<String>)
//
// Enhanced layer (new for this iteration):
//   matchesField(other, message)                        cross-field equality
//   crossField((value, ctx) -> bool, message)           fully general cross-field rule
//   requiredWhen(ctx -> bool, message)                  required only when a condition holds
//   .asWarning()                                        flip the previous rule from ERROR to WARNING
//                                                       (warnings show in orange but do not block enableWhenValid)
//
// All cross-field rules observe a live FieldContext typing in one field
// re-runs every other field's validators automatically.
public class RegistrationFormExample {

    // External validation function: strong-password check.
    private static boolean isStrongPassword(String password) {
        if (password == null || password.length() < 8) return false;
        boolean hasUpper = false, hasLower = false, hasDigit = false, hasSpecial = false;
        for (char c : password.toCharArray()) {
            if      (Character.isUpperCase(c)) hasUpper = true;
            else if (Character.isLowerCase(c)) hasLower = true;
            else if (Character.isDigit(c))     hasDigit = true;
            else                                hasSpecial = true;
        }
        return hasUpper && hasLower && hasDigit && hasSpecial;
    }

    // Curated set of well-known disposable / temporary e-mail service domains.
    // Compiled from the security-research literature and industry blocklists:
    //   * Huh et al., "Preventing Artificially Inflated SMS Attacks…",
    //     USENIX Security 2025  names temp-mail.org, 10minutemail.com,
    //     guerrillamail.com as core disposable infrastructure used by abusers.
    //   * "A hybrid NLP and domain validation technique for disposable email
    //     detection", Egyptian Informatics Journal (Elsevier), 2024.
    //   * Castle Security, "Inside the infrastructure behind fake signups"
    //     (2026 open-source disposable-domain blocklist).
    //   * AtData, "Evolution of Fraud: The Rise of Hyper-Disposable Domains"
    //      notes 46 % of high-risk disposable domains live only a few days,
    //     so this list focuses on the long-lived, brand-stable providers.
    //   * mail7.app and AlternativeTo "Top 12 disposable email services".
    // Each entry is an explicit lower-case domain Set.contains is O(1).
    private static final java.util.Set<String> DISPOSABLE_EMAIL_DOMAINS =
        java.util.Set.of(
            //  research-cited providers 
            "mailinator.com", "tempmail.com", "temp-mail.org", "tempmail.net",
            "10minutemail.com", "10minutemail.net", "10minutemail.de",
            "guerrillamail.com", "guerrillamailblock.com",
            "sharklasers.com", "grr.la", "spam4.me", "pokemail.net",
            "yopmail.com", "yopmail.net", "yopmail.fr",
            "throwawaymail.com", "trashmail.com", "trashmail.de",
            "disposable-mail.com", "dispostable.com",
            "maildrop.cc", "mailnesia.com", "mailcatch.com",
            "mailsac.com", "mailslurp.com",
            
            "fakeinbox.com", "getairmail.com", "mintemail.com",
            "nada.email", "spambox.us", "spamgourmet.com",
            "emailondeck.com", "moakt.com", "mohmal.com",
            "inboxbear.com", "mytemp.email", "spambog.com",
            "harakirimail.com", "byom.de", "mvrht.com", "33mail.com",
            
            "mailinator.net", "tempmail.io", "10minutemail.org"
        );

    // External validation function soft warning when the address sits on a
    // known disposable / temporary inbox service. Domain match is exact
    // (no suffix tricks), so legitimate look-alikes are never flagged.
    private static boolean looksReputable(String email) {
        if (email == null) return true;
        int at = email.lastIndexOf('@');
        if (at < 0 || at == email.length() - 1) return true;   // malformed  let .email() rule flag it
        String domain = email.substring(at + 1).trim().toLowerCase();
        return !DISPOSABLE_EMAIL_DOMAINS.contains(domain);
    }

    public static void main(String[] args) {

        // Mail backend selection:
        //   * If SMTP_USER and SMTP_PASSWORD are set in the environment, send
        //     real mail through Gmail (SMTPS, port 465, App Password auth).
        //     SMTP_USER is the full Gmail address, SMTP_PASSWORD is the 16-char
        //     App Password from https://myaccount.google.com/apppasswords
        //     (spaces are stripped automatically).
        //   * Otherwise fall back to ConsoleEmailSender, which just prints the
        //     verification message to stdout  handy for offline demos / grading.
        EmailSender sender;
        String smtpUser     = System.getenv("SMTP_USER");
        String smtpPassword = System.getenv("SMTP_PASSWORD");
        if (smtpUser != null && !smtpUser.isEmpty()
                && smtpPassword != null && !smtpPassword.isEmpty()) {
            sender = SmtpEmailSender.gmail(smtpUser, smtpPassword);
            System.out.println("[QuickGUI] Email backend: Gmail SMTP as " + smtpUser);
        } else {
            sender = new ConsoleEmailSender();
            System.out.println("[QuickGUI] Email backend: ConsoleEmailSender "
                + "(set SMTP_USER and SMTP_PASSWORD env vars to send real mail)");
        }

        GUI.window("Registration")
           .size(540, 760)
           .label("Create your account")

           .panel("Account Details")

               .label("Username:")
               .textField("username", 20)
                   .required("Username is required")
                   .minLength(3, "Must be at least 3 characters")
                   .maxLength(20, "Cannot exceed 20 characters")
                   .pattern("[a-zA-Z0-9_]+", "Only letters, digits, and underscores")

               .label("Email:")
               .textField("email", 25)
                   .required("Email is required")
                   .email("Please enter a valid email address")
                   // Severity demo: disposable-mail domains are flagged but not blocking.
                   .external(RegistrationFormExample::looksReputable,
                             "That domain looks like a disposable inbox")
                   .asWarning()
                   // Verification flow: a 6-digit code is mailed to the address
                   // the field is not valid until the user enters the code back.
                   .verifyEmail(sender,
                                "Click 'Send verification code' and enter the code you receive")

               .label("Password:")
               .textField("password", 20)
                   .password()                       // bullet-masked + eye-toggle
                   .required("Password is required")
                   .minLength(8, "Must be at least 8 characters")
                   .external(RegistrationFormExample::isStrongPassword,
                             "Must contain upper, lower, digit, and special character")

               .label("Confirm password:")
               .textField("passwordConfirm", 20)
                   .password()                       // also masked
                   .required("Please confirm your password")
                   // Cross-field rule: this value must equal the "password" field.
                   .matchesField("password", "Passwords do not match")

               .label("Age:")
               .textField("age", 5)
                   .numeric("Age must be a number")
                   .range(13, 120, "Age must be between 13 and 120")

           .endPanel()

           .panel("Contact Preference")

               .label("Preferred contact (email / phone):")
               .textField("contactMethod", 10)
                   .required("Please type 'email' or 'phone'")
                   .pattern("(?i)email|phone", "Type either 'email' or 'phone'")

               .label("Phone number:")
               .textField("phone", 15)
                   // Conditional validation: required ONLY when contactMethod == "phone".
                   .requiredWhen(
                       c -> "phone".equalsIgnoreCase(c.get("contactMethod")),
                       "Phone is required when you choose phone contact")
                   // Cross-field rule: when supplied, must look like a phone number.
                   .crossField(
                       (value, c) -> value == null || value.isEmpty()
                                   || value.matches("[+0-9 ()-]{7,}"),
                       "Phone number format looks off")

           .endPanel()

           .panel("Bio")
               .label("Tell us about yourself:")
               .textArea("bio", 4, 40)
                   .maxLength(500, "Bio cannot exceed 500 characters")
                   // Severity demo: short bios are a warning, not an error.
                   .minLength(20, "A longer bio helps us know you better")
                   .asWarning()
           .endPanel()

           .buttonEnableWhenValid("Register",
               () -> System.out.println("Registration submitted!"))
           .button("Cancel",
               () -> System.out.println("Cancelled"))
           .show();
    }
}

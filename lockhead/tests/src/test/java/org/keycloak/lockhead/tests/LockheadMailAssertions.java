package org.keycloak.lockhead.tests;

import java.io.IOException;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import jakarta.mail.Address;
import jakarta.mail.BodyPart;
import jakarta.mail.Message;
import jakarta.mail.MessagingException;
import jakarta.mail.Multipart;
import jakarta.mail.internet.MimeMessage;

import org.keycloak.testframework.mail.MailServer;

/**
 * Reusable mail-catcher helpers for inspecting emails sent by Lockhead SSO during integration tests (LH-012).
 */
public final class LockheadMailAssertions {

    private static final Pattern URL_PATTERN = Pattern.compile("https?://[^\\s\"'<>]+");

    private LockheadMailAssertions() {
    }

    /**
     * Waits for at least {@code expectedCount} incoming emails on the {@link MailServer}.
     */
    public static boolean waitForEmails(MailServer mailServer, int expectedCount, Duration timeout) {
        Objects.requireNonNull(mailServer, "mailServer");
        Objects.requireNonNull(timeout, "timeout");
        return mailServer.waitForIncomingEmail(timeout.toMillis(), expectedCount);
    }

    /**
     * Filters received {@link MimeMessage}s by recipient email address (case-insensitive).
     */
    public static List<CaughtEmail> messagesTo(MailServer mailServer, String recipientEmail) {
        Objects.requireNonNull(mailServer, "mailServer");
        MimeMessage[] received = mailServer.getReceivedMessages();
        return messagesTo(received == null ? List.of() : Arrays.asList(received), recipientEmail);
    }

    /**
     * Filters a list of {@link MimeMessage}s by recipient email address (case-insensitive).
     */
    public static List<CaughtEmail> messagesTo(List<MimeMessage> messages, String recipientEmail) {
        Objects.requireNonNull(messages, "messages");
        Objects.requireNonNull(recipientEmail, "recipientEmail");
        List<CaughtEmail> result = new ArrayList<>();
        for (MimeMessage mime : messages) {
            CaughtEmail parsed = parse(mime);
            if (parsed.recipients().stream().anyMatch(r -> r.equalsIgnoreCase(recipientEmail))) {
                result.add(parsed);
            }
        }
        return List.copyOf(result);
    }

    /**
     * Returns the most recent email sent to {@code recipientEmail}, if any.
     */
    public static Optional<CaughtEmail> lastMessageTo(MailServer mailServer, String recipientEmail) {
        List<CaughtEmail> matching = messagesTo(mailServer, recipientEmail);
        return matching.isEmpty() ? Optional.empty() : Optional.of(matching.get(matching.size() - 1));
    }

    /**
     * Parses a {@link MimeMessage} into an immutable {@link CaughtEmail} record with extracted links.
     */
    public static CaughtEmail parse(MimeMessage message) {
        Objects.requireNonNull(message, "message");
        try {
            List<String> recipients = new ArrayList<>();
            Address[] to = message.getRecipients(Message.RecipientType.TO);
            if (to != null) {
                for (Address address : to) {
                    recipients.add(address.toString());
                }
            }
            String subject = message.getSubject() == null ? "" : message.getSubject();
            String body = extractBodyText(message.getContent());
            List<String> links = extractLinks(body);
            return new CaughtEmail(List.copyOf(recipients), subject, body, links);
        } catch (MessagingException | IOException e) {
            throw new IllegalStateException("Cannot read caught MimeMessage", e);
        }
    }

    /**
     * Extracts all {@code http://} and {@code https://} URLs from an email body.
     */
    public static List<String> extractLinks(String bodyText) {
        if (bodyText == null || bodyText.isBlank()) {
            return List.of();
        }
        List<String> urls = new ArrayList<>();
        Matcher matcher = URL_PATTERN.matcher(bodyText);
        while (matcher.find()) {
            urls.add(matcher.group());
        }
        return List.copyOf(urls);
    }

    private static String extractBodyText(Object content) throws MessagingException, IOException {
        if (content == null) {
            return "";
        }
        if (content instanceof String s) {
            return s;
        }
        if (content instanceof Multipart multipart) {
            StringBuilder sb = new StringBuilder();
            for (int i = 0; i < multipart.getCount(); i++) {
                BodyPart part = multipart.getBodyPart(i);
                String text = extractBodyText(part.getContent());
                if (!text.isBlank()) {
                    if (sb.length() > 0) {
                        sb.append('\n');
                    }
                    sb.append(text);
                }
            }
            return sb.toString();
        }
        return content.toString();
    }

    /**
     * Parsed representation of an email captured by the test mail server.
     */
    public record CaughtEmail(
            List<String> recipients,
            String subject,
            String body,
            List<String> links) {

        public Optional<String> firstLink() {
            return links.isEmpty() ? Optional.empty() : Optional.of(links.get(0));
        }
    }
}

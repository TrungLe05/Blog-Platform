package com.example.blogai.mail;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Fills the branded layout {@code resources/mail/layout.html} (logo, card, one button, footer).
 * Every value except {@code content} is HTML-escaped here; {@code content} is HTML the caller built
 * and must escape user data in itself. Placeholders are replaced in one pass, so a value that
 * contains {@code {{…}}} (e.g. a user's name) is never expanded.
 */
@Component
public class MailTemplates {

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\{(\\w+)}}");

    private final String layout;
    private final String siteUrl;
    private final String logoUrl;

    public MailTemplates(@Value("${app.frontend-url}") String frontendUrl,
                         @Value("${app.mail.logo-url:}") String logoUrl) {
        this.siteUrl = frontendUrl.replaceAll("/+$", "");
        this.logoUrl = logoUrl.isBlank() ? siteUrl + "/email-logo.png" : logoUrl;
        try {
            this.layout = new ClassPathResource("mail/layout.html").getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("mail/layout.html is missing from the classpath", e);
        }
    }

    /**
     * @param preheader   the grey line inbox lists show after the subject
     * @param contentHtml trusted HTML for the card body; escape user data with {@link #escape}
     * @param note        small print under the button (plain text)
     */
    public String render(String subject, String preheader, String heading, String contentHtml,
                         String actionLabel, String actionUrl, String note) {
        Map<String, String> values = Map.of(
                "subject", escape(subject),
                "preheader", escape(preheader),
                "heading", escape(heading),
                "content", contentHtml,
                "actionLabel", escape(actionLabel),
                "actionUrl", escape(actionUrl),
                "note", escape(note),
                "siteUrl", escape(siteUrl),
                "siteHost", escape(host(siteUrl)),
                "logoUrl", escape(logoUrl));
        Matcher m = PLACEHOLDER.matcher(layout);
        StringBuilder out = new StringBuilder(layout.length() + 1024);
        while (m.find()) {
            String value = values.get(m.group(1));
            if (value == null) throw new IllegalStateException("Unknown mail placeholder {{" + m.group(1) + "}}");
            m.appendReplacement(out, Matcher.quoteReplacement(value));
        }
        m.appendTail(out);
        return out.toString();
    }

    public static String escape(String text) {
        return text == null ? "" : HtmlUtils.htmlEscape(text);
    }

    private static String host(String url) {
        try {
            String h = URI.create(url).getHost();
            return h == null ? url : h;
        } catch (IllegalArgumentException e) {
            return url;
        }
    }
}

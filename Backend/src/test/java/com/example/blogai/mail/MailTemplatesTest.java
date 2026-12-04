package com.example.blogai.mail;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class MailTemplatesTest {

    private final MailTemplates templates = new MailTemplates("https://codequill.tech/", "");

    private String render(String contentHtml) {
        return templates.render("Subject", "Preheader", "Confirm your email", contentHtml,
                "Confirm my email", "https://codequill.tech/verify-email?token=abc_DEF-1&x=1", "Small print");
    }

    @Test
    void fillsBrandLogoButtonAndLink() {
        String html = render("<p>Hi</p>");

        assertThat(html).contains("src=\"https://codequill.tech/email-logo.png\"");
        assertThat(html).contains("href=\"https://codequill.tech\"");
        assertThat(html).contains(">codequill.tech</a>");
        assertThat(html).contains("href=\"https://codequill.tech/verify-email?token=abc_DEF-1&amp;x=1\"");
        assertThat(html).contains("Confirm my email").contains("Small print").contains("<p>Hi</p>");
        assertThat(html).doesNotContain("{{");
    }

    @Test
    void userDataIsEscapedAndPlaceholdersInsideValuesAreNotExpanded() {
        String name = "<script>x</script> {{logoUrl}}";
        String html = render("<p>Hi " + MailTemplates.escape(name) + "</p>");

        assertThat(html).doesNotContain("<script>");
        assertThat(html).contains("&lt;script&gt;x&lt;/script&gt; {{logoUrl}}");
    }

    @Test
    void customLogoUrlWins() {
        String html = new MailTemplates("https://codequill.tech", "https://cdn.example/logo.png")
                .render("s", "p", "h", "", "a", "https://codequill.tech", "n");

        assertThat(html).contains("src=\"https://cdn.example/logo.png\"");
    }
}

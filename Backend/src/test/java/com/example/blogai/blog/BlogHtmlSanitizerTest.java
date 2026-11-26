package com.example.blogai.blog;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.assertj.core.api.Assertions.assertThat;

/** Audit H-3: stored XSS through blog content. */
class BlogHtmlSanitizerTest {

    private final BlogHtmlSanitizer sanitizer = new BlogHtmlSanitizer();

    @ParameterizedTest
    @ValueSource(strings = {
            "<p>hi</p><script>alert(1)</script>",
            "<img src=x onerror=alert(document.cookie)>",
            "<a href=\"javascript:alert(1)\">x</a>",
            "<p onclick=\"alert(1)\">x</p>",
            "<iframe src=\"https://evil.example\"></iframe>",
            "<svg><script>alert(1)</script></svg>",
            "<p style=\"background:url(javascript:alert(1))\">x</p>",
            "<img src=\"data:text/html;base64,PHNjcmlwdD5hbGVydCgxKTwvc2NyaXB0Pg==\" onload=alert(1)>",
            "<object data=\"x.swf\"></object><embed src=\"x.swf\">",
            "<form action=\"https://evil.example\"><input name=p></form>",
    })
    void removesScriptVectors(String payload) {
        String out = sanitizer.sanitize(payload).toLowerCase();

        assertThat(out)
                .doesNotContain("<script", "onerror", "onclick", "onload", "javascript:",
                        "<iframe", "<svg", "<object", "<embed", "<form", "<input", "background",
                        "data:text/html");
    }

    @Test
    void keepsTiptapFormatting() {
        String html = "<h2 style=\"text-align: center\">Title</h2>"
                + "<p>Some <strong>bold</strong>, <em>italic</em>, <u>under</u> and <s>strike</s>.</p>"
                + "<ul><li><p>item</p></li></ul><ol><li><p>one</p></li></ol>"
                + "<blockquote><p>quote</p></blockquote>"
                + "<pre><code class=\"language-java\">int x = 1;</code></pre><hr>"
                + "<p><a href=\"https://example.com\" target=\"_blank\">link</a></p>"
                + "<img src=\"https://res.cloudinary.com/demo/image/upload/a.png\" alt=\"a\">";

        String out = sanitizer.sanitize(html);

        assertThat(out)
                .contains("<h2 style=\"text-align: center\">Title</h2>")
                .contains("<strong>bold</strong>", "<em>italic</em>", "<u>under</u>", "<s>strike</s>")
                .contains("<ul>", "<ol>", "<li>", "<blockquote>", "<hr>")
                .contains("<code class=\"language-java\">int x = 1;</code>")
                .contains("href=\"https://example.com\"", "target=\"_blank\"", "rel=\"noopener noreferrer nofollow\"")
                .contains("src=\"https://res.cloudinary.com/demo/image/upload/a.png\"");
    }

    @Test
    void keepsOnlyTextAlignStyleOnTextBlocks() {
        String out = sanitizer.sanitize(
                "<p style=\"text-align: right; color: red\">a</p><span style=\"text-align:center\">b</span>");

        assertThat(out).contains("<p style=\"text-align: right\">a</p>");
        assertThat(out).doesNotContain("color", "<span style");
    }

    @Test
    void keepsBase64ImagesThatFailedToUpload() {
        String out = sanitizer.sanitize("<img src=\"data:image/png;base64,iVBORw0KGgo=\">");

        assertThat(out).contains("src=\"data:image/png;base64,iVBORw0KGgo=\"");
    }

    @Test
    void dropsNonBlankLinkTargets() {
        String out = sanitizer.sanitize("<a href=\"https://example.com\" target=\"_parent\">x</a>");

        assertThat(out).doesNotContain("target=");
    }

    @Test
    void nullAndBlankPassThrough() {
        assertThat(sanitizer.sanitize(null)).isNull();
        assertThat(sanitizer.sanitize("  ")).isEqualTo("  ");
    }

    @Test
    void keepsYoutubeEmbedsFromTheEditor() {
        String html = "<div data-youtube-video=\"\"><iframe width=\"640\" height=\"360\" allowfullscreen=\"true\" "
                + "src=\"https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?modestbranding=1\" onload=\"alert(1)\"></iframe></div>";

        String out = sanitizer.sanitize(html);

        assertThat(out)
                .contains("data-youtube-video")
                .contains("src=\"https://www.youtube-nocookie.com/embed/dQw4w9WgXcQ?modestbranding=1\"")
                .contains("allowfullscreen")
                .doesNotContain("onload");
    }

    @Test
    void keepsShareParametersOfYoutubeEmbedCode() {
        // what YouTube's "Embed" dialog produces, after the editor has turned it into a video node
        String html = "<div data-youtube-video=\"\"><iframe src=\"https://www.youtube.com/embed/mYjenjstDGM?si=rCW0zeHvCf32z7i3&amp;start=60\" "
                + "width=\"640\" height=\"360\" allowfullscreen=\"true\"></iframe></div>";

        assertThat(sanitizer.sanitize(html))
                .contains("src=\"https://www.youtube.com/embed/mYjenjstDGM?si=rCW0zeHvCf32z7i3&amp;start=60\"");
    }

    @ParameterizedTest
    @ValueSource(strings = {
            "<iframe src=\"http://www.youtube.com/embed/dQw4w9WgXcQ\"></iframe>",
            "<iframe src=\"https://www.youtube.com.evil.example/embed/dQw4w9WgXcQ\"></iframe>",
            "<iframe src=\"https://www.youtube.com/watch?v=dQw4w9WgXcQ\"></iframe>",
            "<iframe srcdoc=\"<script>alert(1)</script>\"></iframe>",
    })
    void dropsEveryOtherFrame(String payload) {
        assertThat(sanitizer.sanitize(payload).toLowerCase()).doesNotContain("<iframe", "<script");
    }

    @Test
    void keepsOnlyTheLanguageClassOnCode() {
        String out = sanitizer.sanitize("<pre><code class=\"hljs language-typescript evil\">x</code></pre>");

        assertThat(out).contains("<code class=\"language-typescript\">x</code>");
    }
}

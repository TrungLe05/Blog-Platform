package com.example.blogai.blog;

import org.jsoup.Jsoup;
import org.jsoup.nodes.Document;
import org.jsoup.nodes.Element;
import org.jsoup.safety.Safelist;
import org.springframework.stereotype.Component;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Removes anything from blog HTML that the TipTap editor cannot produce (scripts,
 * event handlers, javascript: URLs, iframes, arbitrary styles…) before it is stored.
 * Audit H-3: content is rendered with dangerouslySetInnerHTML on the frontend.
 */
@Component
public class BlogHtmlSanitizer {

    private static final Pattern TEXT_ALIGN =
            Pattern.compile("text-align\\s*:\\s*(left|center|right|justify)", Pattern.CASE_INSENSITIVE);

    private static final String[] ALIGNABLE = {"p", "h1", "h2", "h3", "h4", "h5", "h6"};

    /** Mirrors the TipTap extensions used in RichEditor (StarterKit, Underline, Image, Link, TextAlign). */
    private static final Safelist SAFELIST = Safelist.relaxed()
            .addTags("s", "hr")
            .addAttributes("a", "target")
            .addAttributes("code", "class")
            .addAttributes("pre", "class")
            .addAttributes(":all", "style")
            // base64 images normally get uploaded to Cloudinary first; keep them if the upload failed
            .addProtocols("img", "src", "data")
            .addEnforcedAttribute("a", "rel", "noopener noreferrer nofollow");

    public String sanitize(String html) {
        if (html == null || html.isBlank()) return html;

        String cleaned = Jsoup.clean(html, "", SAFELIST, new Document.OutputSettings().prettyPrint(false));

        // Safelist cannot filter CSS values: keep only text-align on block text, drop every other style
        Document doc = Jsoup.parseBodyFragment(cleaned);
        doc.outputSettings().prettyPrint(false);
        for (Element el : doc.select("[style]")) {
            Matcher m = TEXT_ALIGN.matcher(el.attr("style"));
            if (isAlignable(el) && m.find()) {
                el.attr("style", "text-align: " + m.group(1).toLowerCase());
            } else {
                el.removeAttr("style");
            }
        }
        // data: URLs are only kept for real images
        for (Element img : doc.select("img[src^=data:]")) {
            if (!img.attr("src").toLowerCase().startsWith("data:image/")) img.removeAttr("src");
        }
        // a target is only allowed to open a new tab
        for (Element a : doc.select("a[target]")) {
            if (!"_blank".equals(a.attr("target"))) a.removeAttr("target");
        }
        return doc.body().html();
    }

    private static boolean isAlignable(Element el) {
        for (String tag : ALIGNABLE) {
            if (el.normalName().equals(tag)) return true;
        }
        return false;
    }
}

package com.example.blogai.seo;

import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import lombok.experimental.NonFinal;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.util.concurrent.atomic.AtomicReference;

/**
 * sitemap.xml and robots.txt for search engines (docs/seo.md). Caddy serves them at
 * /sitemap.xml and /robots.txt. URLs are built from {@code app.frontend-url} (https://codequill.tech
 * in production). The sitemap lists the home page, Explore and every public story, and is cached for
 * a few minutes because crawlers may fetch it often.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class SeoService {

    /** One sitemap file may hold 50,000 URLs; keep room for the fixed pages. */
    static final int MAX_STORIES = 49_000;
    static final Duration CACHE_FOR = Duration.ofMinutes(10);
    private static final DateTimeFormatter W3C_DATE = DateTimeFormatter.ISO_LOCAL_DATE.withZone(ZoneOffset.UTC);

    BlogRepository blogRepository;

    @NonFinal
    @Value("${app.frontend-url}")
    String frontendUrl;

    record Cached(String xml, Instant builtAt) {}

    AtomicReference<Cached> cache = new AtomicReference<>();

    @Transactional(readOnly = true)
    public String sitemap() {
        Cached c = cache.get();
        if (c != null && c.builtAt().plus(CACHE_FOR).isAfter(Instant.now())) return c.xml();
        String xml = buildSitemap();
        cache.set(new Cached(xml, Instant.now()));
        return xml;
    }

    public String robots() {
        // private areas carry no content for search; /blog/... and /explore are what we want found
        return """
                User-agent: *
                Allow: /
                Disallow: /dashboard
                Disallow: /messages
                Disallow: /admin
                Disallow: /user/
                Disallow: /login
                Disallow: /register
                Disallow: /verify-email
                Disallow: /oauth2/
                Disallow: /auth/
                Disallow: /api/

                Sitemap: %s/sitemap.xml
                """.formatted(base());
    }

    private String buildSitemap() {
        String base = base();
        StringBuilder xml = new StringBuilder(64 * 1024);
        xml.append("<?xml version=\"1.0\" encoding=\"UTF-8\"?>\n");
        xml.append("<urlset xmlns=\"http://www.sitemaps.org/schemas/sitemap/0.9\">\n");
        url(xml, base + "/", null);
        url(xml, base + "/explore", null);
        for (var entry : blogRepository.findSitemapEntries(
                BlogStatus.PUBLISHED, ModerationState.HIDDEN, PageRequest.of(0, MAX_STORIES))) {
            url(xml, base + "/blog/" + entry.getId(), entry.getUpdatedAt());
        }
        xml.append("</urlset>\n");
        return xml.toString();
    }

    private static void url(StringBuilder xml, String loc, Instant lastModified) {
        xml.append("  <url><loc>").append(escape(loc)).append("</loc>");
        if (lastModified != null) xml.append("<lastmod>").append(W3C_DATE.format(lastModified)).append("</lastmod>");
        xml.append("</url>\n");
    }

    private String base() {
        return frontendUrl.replaceAll("/+$", "");
    }

    private static String escape(String s) {
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
                .replace("\"", "&quot;").replace("'", "&apos;");
    }
}

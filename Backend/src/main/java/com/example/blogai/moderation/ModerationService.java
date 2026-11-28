package com.example.blogai.moderation;

import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.jsoup.Jsoup;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Entry point from BlogService (docs/admin-roadmap.md §3.3): when a story is published, or a
 * published story is edited, mark it PENDING in the author's transaction and check it with the
 * model after commit, asynchronously. Drafts are never checked; unchanged text is not sent again;
 * a hidden story stays hidden until an admin decides (the author can appeal).
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class ModerationService {

    ModerationSettings settings;
    ModerationWorker worker;

    /** Call with the managed entity after its new content is set, inside the saving transaction. */
    public void requestCheck(Blog blog) {
        if (!settings.isEnabled() || blog.getStatus() != BlogStatus.PUBLISHED) return;
        if (blog.getModerationState() == ModerationState.HIDDEN) return;
        String hash = contentHash(blog);
        if (hash.equals(blog.getModeratedHash()) && blog.getModerationState() != ModerationState.PENDING) return;

        if (blog.getModerationState() != ModerationState.FLAGGED) {
            blog.setModerationState(ModerationState.PENDING);
        }
        var blogId = blog.getId();
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() { worker.check(blogId); }
            });
        } else {
            worker.check(blogId);
        }
    }

    /** SHA-256 of title, summary and the visible text of the content. */
    public static String contentHash(Blog blog) {
        String text = (blog.getTitle() == null ? "" : blog.getTitle()) + "\n"
                + (blog.getSummary() == null ? "" : blog.getSummary()) + "\n"
                + plainText(blog.getContent());
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    /** The story as text (code blocks included), without HTML. */
    public static String plainText(String html) {
        return html == null ? "" : Jsoup.parse(html).text();
    }
}

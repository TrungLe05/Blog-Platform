package com.example.blogai.moderation;

import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.Blog;
import com.example.blogai.blog.entity.ModerationState;

import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** Retries stories whose moderation call failed (still PENDING), 50 at a time (admin-roadmap §3.3). */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "app.moderation.enabled", havingValue = "true", matchIfMissing = true)
public class ModerationScheduler {

    private final BlogRepository blogRepository;
    private final ModerationWorker worker;

    @Scheduled(initialDelayString = "${app.moderation.retry-interval:PT10M}",
               fixedDelayString = "${app.moderation.retry-interval:PT10M}")
    public void retryPending() {
        for (Blog blog : blogRepository.findTop50ByModerationStateOrderByUpdatedAtAsc(ModerationState.PENDING)) {
            worker.check(blog.getId());
        }
    }
}

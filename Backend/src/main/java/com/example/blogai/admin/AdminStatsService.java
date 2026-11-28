package com.example.blogai.admin;

import com.example.blogai.admin.dto.AdminStatsResponse;
import com.example.blogai.admin.dto.AdminStatsResponse.DayCount;
import com.example.blogai.blog.BlogRepository;
import com.example.blogai.blog.entity.BlogStatus;
import com.example.blogai.blog.entity.ModerationState;
import com.example.blogai.moderation.ModerationReportRepository;
import com.example.blogai.moderation.entity.ModerationReport;
import com.example.blogai.user.UserRepository;
import com.example.blogai.user.entity.AccountStatus;

import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
import jakarta.persistence.EntityManager;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.sql.Date;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Business numbers for the admin overview (docs/admin-roadmap.md §4.1), counted in the database.
 * System metrics (latency, JVM, errors) belong in Grafana, not here.
 */
@Service
@RequiredArgsConstructor
public class AdminStatsService {

    private static final int DAYS = 14;

    private final UserRepository userRepository;
    private final BlogRepository blogRepository;
    private final ModerationReportRepository reportRepository;
    private final MeterRegistry meterRegistry;
    private final EntityManager entityManager;

    @Value("${app.admin.grafana-url:}")
    private String grafanaUrl;

    @Transactional(readOnly = true)
    public AdminStatsResponse stats() {
        Instant weekAgo = Instant.now().minus(Duration.ofDays(7));

        long aiRequests = 0, aiErrors = 0;
        double aiSeconds = 0;
        for (Timer t : meterRegistry.find("codequill.ai.requests").timers()) {
            aiRequests += t.count();
            aiSeconds += t.totalTime(java.util.concurrent.TimeUnit.SECONDS);
            if ("error".equals(t.getId().getTag("outcome"))) aiErrors += t.count();
        }

        return AdminStatsResponse.builder()
                .usersTotal(userRepository.count())
                .usersNew7d(userRepository.countByCreatedAtAfter(weekAgo))
                .usersWarned(userRepository.countByStatus(AccountStatus.WARNED))
                .usersSuspended(userRepository.countByStatus(AccountStatus.SUSPENDED))
                .blogsPublished(blogRepository.countByStatus(BlogStatus.PUBLISHED))
                .blogsPublished7d(blogRepository.countByStatusAndCreatedAtAfter(BlogStatus.PUBLISHED, weekAgo))
                .blogsFlagged(blogRepository.countByModerationState(ModerationState.FLAGGED))
                .blogsHidden(blogRepository.countByModerationState(ModerationState.HIDDEN))
                .blogsPending(blogRepository.countByModerationState(ModerationState.PENDING))
                .reportsOpen(reportRepository.countByStatus(ModerationReport.Status.OPEN))
                .userReports7d(reportRepository.countBySourceAndCreatedAtAfter(ModerationReport.Source.USER_REPORT, weekAgo))
                .aiRequests(aiRequests)
                .aiErrors(aiErrors)
                .aiMeanSeconds(aiRequests == 0 ? 0 : aiSeconds / aiRequests)
                .signups(daily("SELECT CAST(created_at AS date) AS d, COUNT(*) FROM users "
                        + "WHERE created_at >= :since GROUP BY d"))
                .publications(daily("SELECT CAST(created_at AS date) AS d, COUNT(*) FROM blogs "
                        + "WHERE status = 'PUBLISHED' AND created_at >= :since GROUP BY d"))
                .grafanaUrl(grafanaUrl)
                .build();
    }

    /** Counts per UTC day for the last {@link #DAYS} days, zero-filled. */
    private List<DayCount> daily(String sql) {
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        LocalDate first = today.minusDays(DAYS - 1);
        @SuppressWarnings("unchecked")
        List<Object[]> rows = entityManager.createNativeQuery(sql)
                .setParameter("since", first.atStartOfDay(ZoneOffset.UTC).toInstant())
                .getResultList();
        Map<LocalDate, Long> byDay = new HashMap<>();
        for (Object[] row : rows) {
            LocalDate day = row[0] instanceof Date d ? d.toLocalDate() : LocalDate.parse(row[0].toString());
            byDay.put(day, ((Number) row[1]).longValue());
        }
        List<DayCount> out = new ArrayList<>(DAYS);
        for (LocalDate d = first; !d.isAfter(today); d = d.plusDays(1)) {
            out.add(new DayCount(d.toString(), byDay.getOrDefault(d, 0L)));
        }
        return out;
    }
}

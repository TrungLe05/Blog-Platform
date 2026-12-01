package com.example.blogai.metrics.dto;

import java.util.List;
import java.util.Map;

/**
 * The admin Metrics tab: the Grafana dashboard's panels (deploy/grafana/codequill-dashboard.json) computed from
 * the in-app samples. Times are epoch milliseconds; latencies are seconds.
 *
 * @param stepSeconds       width of one chart point
 * @param collectingSinceMs when sampling started (data before it does not exist, e.g. after a restart)
 */
public record MetricsResponse(
        long fromMs,
        long toMs,
        long stepSeconds,
        long sampleSeconds,
        long collectingSinceMs,
        Options options,
        Summary summary,
        /* requests per second, keys 2xx|3xx|4xx|5xx */
        Series httpRequests,
        /* keys p50|p95|p99|mean */
        Series httpLatency,
        List<EndpointRow> endpoints,
        /* calls per minute, keys ok|error */
        Series aiCalls,
        /* keys p50|p95|p99|mean */
        Series aiLatency,
        List<FeatureRow> aiFeatures,
        /* events per step, one key per tag value */
        Series moderationVerdicts,
        Series logins,
        Series rateLimited,
        /* averages per step */
        Series heap,
        Series cpu,
        Series dbConnections,
        Series wsSessions) {

    /** Values the filters can take, from the samples in range. */
    public record Options(List<String> uris, List<String> methods, List<String> aiFeatures) {
    }

    /** Headline numbers: totals over the range and the latest gauge values. */
    public record Summary(long requests, double requestsPerSecond, double errorRatio5xx, Double latencyP95,
                          long aiCalls, long aiErrors, Double aiLatencyP95,
                          Double heapUsed, Double heapMax, Double dbActive, Double dbMax,
                          Double wsSessions, Double processCpu, Double threads) {
    }

    /**
     * @param keys   series names, in a fixed order (the frontend colours by position in this list)
     * @param points {@code {"t": epochMs, key: value…}}; a missing key means no data in that step
     */
    public record Series(List<String> keys, List<Map<String, Object>> points) {
    }

    public record EndpointRow(String method, String uri, long count, long errors4xx, long errors5xx,
                              double meanSeconds, Double p95Seconds) {
    }

    public record FeatureRow(String feature, long count, long errors, double meanSeconds, Double p95Seconds) {
    }
}

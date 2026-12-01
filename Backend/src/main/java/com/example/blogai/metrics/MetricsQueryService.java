package com.example.blogai.metrics;

import com.example.blogai.metrics.MetricsSample.CounterDelta;
import com.example.blogai.metrics.MetricsSample.TimerDelta;
import com.example.blogai.metrics.dto.MetricsResponse;
import com.example.blogai.metrics.dto.MetricsResponse.EndpointRow;
import com.example.blogai.metrics.dto.MetricsResponse.FeatureRow;
import com.example.blogai.metrics.dto.MetricsResponse.Series;

import io.micrometer.core.instrument.Meter;
import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.function.Function;

/**
 * Turns the in-memory samples into the series the admin Metrics tab draws. The maths follows the Grafana panels:
 * rates divide by the time the samples cover, quantiles interpolate inside histogram buckets like
 * PromQL's {@code histogram_quantile}.
 */
@Service
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class MetricsQueryService {

    static final String HTTP = "http.server.requests";
    static final String AI = "codequill.ai.requests";
    static final List<String> STATUS_CLASSES = List.of("2xx", "3xx", "4xx", "5xx");
    static final List<String> QUANTILE_KEYS = List.of("p50", "p95", "p99", "mean");
    /** About this many points per chart, whatever the range. */
    static final int TARGET_POINTS = 60;

    MetricsRecorder recorder;

    /**
     * @param range           how far back to look (capped by the retention)
     * @param uri             only this endpoint (as tagged, e.g. "/blogs/{id}"); null = all
     * @param method          only this HTTP method; null = all
     * @param status          only this status class ("2xx"…"5xx"); null = all
     * @param includeInternal also count /actuator/** (Prometheus scrapes and health checks)
     * @param feature         only this AI feature tag (e.g. "rewrite.improve"); null = all
     */
    public MetricsResponse query(Duration range, String uri, String method, String status,
                                 boolean includeInternal, String feature, long nowMs) {
        long sampleSec = Math.max(1, recorder.intervalSeconds());
        long rawStep = Math.ceilDiv(range.toSeconds(), TARGET_POINTS);
        long stepSec = Math.max(sampleSec, Math.ceilDiv(rawStep, sampleSec) * sampleSec);
        long stepMs = stepSec * 1000;
        long fromMs = nowMs - range.toMillis();

        TreeMap<Long, Bucket> buckets = new TreeMap<>();
        TimerAcc httpAll = new TimerAcc();
        TimerAcc aiAll = new TimerAcc();
        Map<String, TimerAcc> endpoints = new HashMap<>();
        Map<String, TimerAcc> features = new HashMap<>();
        TreeSet<String> uris = new TreeSet<>();
        TreeSet<String> methods = new TreeSet<>();
        TreeSet<String> aiFeatureNames = new TreeSet<>();
        long requests5xx = 0;
        double coveredSec = 0;
        MetricsSample last = null;

        for (MetricsSample s : recorder.since(fromMs)) {
            Bucket b = buckets.computeIfAbsent(Math.floorDiv(s.epochMs(), stepMs) * stepMs, k -> new Bucket());
            b.seconds += s.intervalSeconds();
            coveredSec += s.intervalSeconds();
            last = s;
            s.gauges().forEach((k, v) -> b.gauges.merge(k, v, Double::sum));
            b.gaugeSamples++;

            for (TimerDelta t : s.timers()) {
                Meter.Id id = t.id();
                if (HTTP.equals(id.getName())) {
                    String u = tag(id, "uri");
                    if (!includeInternal && u.startsWith("/actuator")) continue;
                    uris.add(u);
                    methods.add(tag(id, "method"));
                    String cls = statusClass(tag(id, "status"));
                    if (uri != null && !uri.equals(u)) continue;
                    if (method != null && !method.equalsIgnoreCase(tag(id, "method"))) continue;
                    if (status != null && !status.equals(cls)) continue;
                    b.httpByClass.merge(cls, (double) t.count(), Double::sum);
                    b.httpLatency.add(t);
                    httpAll.add(t);
                    if ("5xx".equals(cls)) requests5xx += t.count();
                    TimerAcc e = endpoints.computeIfAbsent(tag(id, "method") + " " + u, k -> new TimerAcc());
                    e.add(t);
                    if ("4xx".equals(cls)) e.errorsA += t.count();
                    if ("5xx".equals(cls)) e.errorsB += t.count();
                } else if (AI.equals(id.getName())) {
                    String f = tag(id, "feature");
                    aiFeatureNames.add(f);
                    if (feature != null && !feature.equals(f)) continue;
                    String outcome = "ok".equals(tag(id, "outcome")) ? "ok" : "error";
                    b.aiByOutcome.merge(outcome, (double) t.count(), Double::sum);
                    b.aiLatency.add(t);
                    aiAll.add(t);
                    TimerAcc fa = features.computeIfAbsent(f, k -> new TimerAcc());
                    fa.add(t);
                    if ("error".equals(outcome)) fa.errorsA += t.count();
                }
            }
            for (CounterDelta c : s.counters()) {
                String key = switch (c.id().getName()) {
                    case "codequill.moderation.verdicts" -> "verdict";
                    case "codequill.auth.logins" -> "outcome";
                    default -> "scope";
                };
                b.counters.computeIfAbsent(c.id().getName(), k -> new HashMap<>())
                        .merge(tag(c.id(), key), c.count(), Double::sum);
            }
        }

        // series
        Series httpRequests = series(buckets, STATUS_CLASSES, b -> perSecond(b.httpByClass, b.seconds, STATUS_CLASSES));
        Series httpLatency = series(buckets, QUANTILE_KEYS, b -> b.httpLatency.quantiles());
        Series aiCalls = series(buckets, List.of("ok", "error"),
                b -> scale(b.aiByOutcome, 60 / Math.max(b.seconds, 1e-9), List.of("ok", "error")));
        Series aiLatency = series(buckets, QUANTILE_KEYS, b -> b.aiLatency.quantiles());
        Series moderation = counterSeries(buckets, "codequill.moderation.verdicts");
        Series logins = counterSeries(buckets, "codequill.auth.logins");
        Series rateLimited = counterSeries(buckets, "codequill.rate.limited");
        Series heap = gaugeSeries(buckets, List.of("heapUsed", "heapMax"));
        Series cpu = gaugeSeries(buckets, List.of("processCpu", "systemCpu"));
        Series db = gaugeSeries(buckets, List.of("dbActive", "dbMax"));
        Series ws = gaugeSeries(buckets, List.of("wsSessions"));

        // tables
        List<EndpointRow> endpointRows = endpoints.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, TimerAcc> e) -> e.getValue().count).reversed())
                .limit(50)
                .map(e -> {
                    String[] mu = e.getKey().split(" ", 2);
                    TimerAcc a = e.getValue();
                    return new EndpointRow(mu[0], mu[1], a.count, a.errorsA, a.errorsB, a.mean(), a.quantile(0.95));
                })
                .toList();
        List<FeatureRow> featureRows = features.entrySet().stream()
                .sorted(Comparator.comparingLong((Map.Entry<String, TimerAcc> e) -> e.getValue().count).reversed())
                .map(e -> new FeatureRow(e.getKey(), e.getValue().count, e.getValue().errorsA,
                        e.getValue().mean(), e.getValue().quantile(0.95)))
                .toList();

        long aiErrors = features.values().stream().mapToLong(a -> a.errorsA).sum();
        Map<String, Double> g = last == null ? Map.of() : last.gauges();
        var summary = new MetricsResponse.Summary(
                httpAll.count, coveredSec > 0 ? httpAll.count / coveredSec : 0,
                httpAll.count > 0 ? (double) requests5xx / httpAll.count : 0, httpAll.quantile(0.95),
                aiAll.count, aiErrors, aiAll.quantile(0.95),
                g.get("heapUsed"), g.get("heapMax"), g.get("dbActive"), g.get("dbMax"),
                g.get("wsSessions"), g.get("processCpu"), g.get("threads"));

        return new MetricsResponse(fromMs, nowMs, stepSec, sampleSec, recorder.collectingSinceMs(),
                new MetricsResponse.Options(List.copyOf(uris), List.copyOf(methods), List.copyOf(aiFeatureNames)),
                summary, httpRequests, httpLatency, endpointRows, aiCalls, aiLatency, featureRows,
                moderation, logins, rateLimited, heap, cpu, db, ws);
    }

    // ---------------------------------------------------------------- helpers

    private static String tag(Meter.Id id, String key) {
        String v = id.getTag(key);
        return v == null ? "none" : v;
    }

    static String statusClass(String status) {
        return status != null && status.length() == 3 && Character.isDigit(status.charAt(0))
                ? status.charAt(0) + "xx" : "other";
    }

    private static Map<String, Double> perSecond(Map<String, Double> counts, double seconds, List<String> keys) {
        return scale(counts, 1 / Math.max(seconds, 1e-9), keys);
    }

    /** Every key gets a value (0 when nothing happened), so a quiet step draws as zero, not as a gap. */
    private static Map<String, Double> scale(Map<String, Double> counts, double factor, List<String> keys) {
        Map<String, Double> out = new LinkedHashMap<>();
        for (String k : keys) out.put(k, counts.getOrDefault(k, 0.0) * factor);
        return out;
    }

    private static Series series(TreeMap<Long, Bucket> buckets, List<String> keys,
                                 Function<Bucket, Map<String, Double>> values) {
        List<Map<String, Object>> points = new ArrayList<>(buckets.size());
        buckets.forEach((t, b) -> {
            Map<String, Object> p = new LinkedHashMap<>();
            p.put("t", t);
            values.apply(b).forEach((k, v) -> {
                if (v != null && Double.isFinite(v)) p.put(k, round(v));
            });
            points.add(p);
        });
        return new Series(keys, points);
    }

    private static Series counterSeries(TreeMap<Long, Bucket> buckets, String name) {
        TreeSet<String> keys = new TreeSet<>();
        buckets.values().forEach(b -> keys.addAll(b.counters.getOrDefault(name, Map.of()).keySet()));
        List<String> keyList = List.copyOf(keys);
        return series(buckets, keyList, b -> scale(b.counters.getOrDefault(name, Map.of()), 1, keyList));
    }

    private static Series gaugeSeries(TreeMap<Long, Bucket> buckets, List<String> keys) {
        return series(buckets, keys, b -> {
            Map<String, Double> out = new LinkedHashMap<>();
            for (String k : keys) {
                Double sum = b.gauges.get(k);
                if (sum != null && b.gaugeSamples > 0) out.put(k, sum / b.gaugeSamples);
            }
            return out;
        });
    }

    private static double round(double v) {
        if (v == 0) return 0;
        double scale = Math.pow(10, Math.max(0, 4 - (int) Math.floor(Math.log10(Math.abs(v)))));
        return Math.round(v * scale) / scale;
    }

    /** {@code histogram_quantile} over cumulative counts at {@link MetricsRecorder#LATENCY_BOUNDS}. */
    static Double quantile(double q, long[] cumulative, long count) {
        if (cumulative == null || count <= 0) return null;
        double rank = q * count;
        double[] bounds = MetricsRecorder.LATENCY_BOUNDS;
        long prevCount = 0;
        double prevBound = 0;
        for (int i = 0; i < bounds.length; i++) {
            if (cumulative[i] >= rank) {
                long inBucket = cumulative[i] - prevCount;
                if (inBucket <= 0) return bounds[i];
                return prevBound + (bounds[i] - prevBound) * (rank - prevCount) / inBucket;
            }
            prevCount = cumulative[i];
            prevBound = bounds[i];
        }
        return bounds[bounds.length - 1]; // in the +Inf bucket: like Prometheus, report the highest bound
    }

    // ---------------------------------------------------------------- accumulators

    private static final class Bucket {
        double seconds;
        int gaugeSamples;
        final Map<String, Double> gauges = new HashMap<>();
        final Map<String, Double> httpByClass = new HashMap<>();
        final Map<String, Double> aiByOutcome = new HashMap<>();
        final TimerAcc httpLatency = new TimerAcc();
        final TimerAcc aiLatency = new TimerAcc();
        final Map<String, Map<String, Double>> counters = new HashMap<>();
    }

    private static final class TimerAcc {
        long count;
        double totalSeconds;
        long[] cumulative;
        boolean noHistogram;
        long errorsA;
        long errorsB;

        void add(TimerDelta t) {
            count += t.count();
            totalSeconds += t.totalSeconds();
            if (t.cumulative() == null) {
                noHistogram = true;
                return;
            }
            if (cumulative == null) cumulative = new long[t.cumulative().length];
            for (int i = 0; i < cumulative.length; i++) cumulative[i] += t.cumulative()[i];
        }

        double mean() {
            return count == 0 ? 0 : totalSeconds / count;
        }

        Double quantile(double q) {
            return noHistogram ? null : MetricsQueryService.quantile(q, cumulative, count);
        }

        Map<String, Double> quantiles() {
            Map<String, Double> out = new LinkedHashMap<>();
            if (count == 0) return out;
            out.put("p50", quantile(0.5));
            out.put("p95", quantile(0.95));
            out.put("p99", quantile(0.99));
            out.put("mean", mean());
            return out;
        }
    }
}

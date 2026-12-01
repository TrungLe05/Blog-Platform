package com.example.blogai.metrics;

import com.example.blogai.metrics.dto.MetricsResponse;

import io.micrometer.core.instrument.Counter;
import io.micrometer.core.instrument.Timer;
import io.micrometer.prometheusmetrics.PrometheusConfig;
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/** The in-app copy of the Prometheus metrics behind the admin Metrics tab, on a real Prometheus registry. */
class MetricsRecorderTest {

    private static final long T0 = 1_800_000_000_000L;

    private PrometheusMeterRegistry registry;
    private MetricsRecorder recorder;
    private MetricsQueryService query;

    @BeforeEach
    void setUp() {
        registry = new PrometheusMeterRegistry(PrometheusConfig.DEFAULT);
        recorder = new MetricsRecorder(registry, Duration.ofSeconds(30), Duration.ofHours(24));
        query = new MetricsQueryService(recorder);
    }

    private void request(String uri, String status, long millis) {
        Timer.builder("http.server.requests").publishPercentileHistogram()
                .tags("uri", uri, "method", "GET", "status", status, "outcome", "x")
                .register(registry).record(Duration.ofMillis(millis));
    }

    private MetricsResponse all(long nowMs) {
        return query.query(Duration.ofHours(1), null, null, null, false, null, nowMs);
    }

    @Test
    void storesOnlyWhatHappenedSinceThePreviousSample() {
        request("/blogs", "200", 20);
        recorder.sample(T0); // primes: what happened before sampling started is not charted

        for (int i = 0; i < 90; i++) request("/blogs", "200", 40);
        for (int i = 0; i < 10; i++) request("/blogs", "500", 900);
        Counter.builder("codequill.auth.logins").tags("outcome", "OK").register(registry).increment(3);
        recorder.sample(T0 + 30_000);

        MetricsResponse res = all(T0 + 30_000);
        assertThat(res.summary().requests()).isEqualTo(100);
        assertThat(res.summary().errorRatio5xx()).isEqualTo(0.1);
        assertThat(res.summary().requestsPerSecond()).isCloseTo(100 / 30.0, within(1e-9));
        // 90% under 50 ms, the slowest 10% between 0.5 and 1 s
        assertThat(res.summary().latencyP95()).isBetween(0.5, 1.0);
        assertThat(res.httpLatency().points().getFirst().get("p50")).isInstanceOf(Double.class);
        assertThat((Double) res.httpLatency().points().getFirst().get("p50")).isBetween(0.025, 0.05);
        assertThat(res.logins().keys()).containsExactly("OK");
        assertThat(res.logins().points().getFirst().get("OK")).isEqualTo(3.0);

        recorder.sample(T0 + 60_000); // quiet interval
        assertThat(all(T0 + 60_000).summary().requests()).isEqualTo(100);
    }

    @Test
    void filtersByEndpointStatusAndHidesActuatorByDefault() {
        recorder.sample(T0);
        request("/blogs", "200", 10);
        request("/blogs/{id}", "404", 10);
        request("/actuator/prometheus", "200", 5);
        recorder.sample(T0 + 30_000);

        MetricsResponse res = all(T0 + 30_000);
        assertThat(res.summary().requests()).isEqualTo(2);
        assertThat(res.options().uris()).containsExactly("/blogs", "/blogs/{id}");

        MetricsResponse only4xx = query.query(Duration.ofHours(1), null, null, "4xx", false, null, T0 + 30_000);
        assertThat(only4xx.summary().requests()).isEqualTo(1);
        assertThat(only4xx.endpoints()).extracting(MetricsResponse.EndpointRow::uri).containsExactly("/blogs/{id}");
        // the dropdown keeps every endpoint while a filter is on
        assertThat(only4xx.options().uris()).hasSize(2);

        MetricsResponse withInternal = query.query(Duration.ofHours(1), null, null, null, true, null, T0 + 30_000);
        assertThat(withInternal.summary().requests()).isEqualTo(3);
    }

    @Test
    void dropsSamplesOlderThanTheRetention() {
        recorder = new MetricsRecorder(registry, Duration.ofSeconds(30), Duration.ofMinutes(1));
        recorder.sample(T0);
        for (long t = 1; t <= 5; t++) recorder.sample(T0 + t * 30_000);
        assertThat(recorder.since(0)).hasSize(3); // T0+90s, +120s, +150s
    }

    @Test
    void quantileInterpolatesInsideTheBucket() {
        // bounds 0.005, 0.01, 0.025 …: 10 values ≤ 5 ms, 10 more ≤ 10 ms
        long[] cumulative = new long[MetricsRecorder.LATENCY_BOUNDS.length];
        cumulative[0] = 10;
        for (int i = 1; i < cumulative.length; i++) cumulative[i] = 20;
        assertThat(MetricsQueryService.quantile(0.75, cumulative, 20)).isCloseTo(0.0075, within(1e-9));
        assertThat(MetricsQueryService.quantile(0.5, null, 20)).isNull();
        assertThat(MetricsQueryService.statusClass("503")).isEqualTo("5xx");
    }
}

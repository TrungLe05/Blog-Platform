package com.example.blogai.admin;

import com.example.blogai.common.exception.AppException;
import com.example.blogai.common.exception.ErrorCode;
import com.example.blogai.common.response.ApiResponse;
import com.example.blogai.metrics.MetricsQueryService;
import com.example.blogai.metrics.dto.MetricsResponse;

import lombok.AccessLevel;
import lombok.RequiredArgsConstructor;
import lombok.experimental.FieldDefaults;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Duration;
import java.util.Map;

/**
 * System metrics for the admin Metrics tab, read from the in-app samples of the Prometheus registry
 * (metrics.MetricsRecorder). Grafana keeps the long history; this covers the last 24 hours since the last restart.
 */
@RestController
@RequestMapping("/admin/metrics")
@PreAuthorize("hasRole('ADMIN')")
@RequiredArgsConstructor
@FieldDefaults(level = AccessLevel.PRIVATE, makeFinal = true)
public class AdminMetricsController {

    static final Map<String, Duration> RANGES = Map.of(
            "15m", Duration.ofMinutes(15),
            "1h", Duration.ofHours(1),
            "3h", Duration.ofHours(3),
            "6h", Duration.ofHours(6),
            "12h", Duration.ofHours(12),
            "24h", Duration.ofHours(24));

    MetricsQueryService metricsQueryService;

    @GetMapping
    public ApiResponse<MetricsResponse> metrics(@RequestParam(defaultValue = "1h") String range,
                                                @RequestParam(required = false) String uri,
                                                @RequestParam(required = false) String method,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "false") boolean includeInternal,
                                                @RequestParam(required = false) String feature) {
        Duration duration = RANGES.get(range);
        if (duration == null) throw new AppException(ErrorCode.INVALID_REQUEST);
        if (blankToNull(status) != null && !status.matches("[2-5]xx")) throw new AppException(ErrorCode.INVALID_REQUEST);
        return ApiResponse.<MetricsResponse>builder()
                .result(metricsQueryService.query(duration, blankToNull(uri), blankToNull(method), blankToNull(status),
                        includeInternal, blankToNull(feature), System.currentTimeMillis()))
                .build();
    }

    private static String blankToNull(String s) {
        return s == null || s.isBlank() ? null : s;
    }
}

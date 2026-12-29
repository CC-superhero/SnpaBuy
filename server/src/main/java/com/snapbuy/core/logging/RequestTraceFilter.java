package com.snapbuy.core.logging;

import com.snapbuy.modules.log.entity.ApiLog;
import com.snapbuy.modules.log.entity.ErrorLog;

import jakarta.servlet.*;
import jakarta.servlet.http.*;
import java.io.IOException;
import java.util.Set;
import java.util.concurrent.ThreadLocalRandom;
import java.util.regex.Pattern;
import org.slf4j.MDC;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
@Order(-110)
public class RequestTraceFilter extends OncePerRequestFilter {
    private final DiagnosticWriter writer;
    private final int slow;
    private final double sample;
    private static final Set<String> POLL = Set.of("/api/products/detail","/api/market/detail","/api/user/messages",
            "/api/user/payments/status","/api/products/storefront");
    private static final Set<String> IMAGE = Set.of("/api/images","/api/images/original","/api/user/profile/images");
    private static final Pattern WRITE = Pattern.compile(".*/(update|register|verification-code|login|logout|refresh|revoke|save|grant|remove|ban|activate|transfer|quantity|unlist|delete|image|create|online|buy|read|purchase|reserve|pay|cancel)$");

    public RequestTraceFilter(DiagnosticWriter writer, @Value("${snapbuy.diagnostics.slow-ms}") int slow,
                              @Value("${snapbuy.diagnostics.sample-rate}") double sample) {
        if (slow < 1 || !(sample >= 0 && sample <= 1)) throw new IllegalArgumentException("日志采样率或慢请求阈值无效");
        this.writer = writer;
        this.slow = slow;
        this.sample = sample;
    }

    private int operation(String path) {
        if (POLL.contains(path)) return 3;
        if (IMAGE.contains(path)) return 4;
        if (WRITE.matcher(path).matches() || path.startsWith("/api/admin/users/points")
                || path.equals("/api/admin/users/coupons") || path.endsWith("/inventory/list")) return 1;
        return 2;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws IOException, ServletException {
        var path = req.getRequestURI().substring(req.getContextPath().length());
        if (!path.startsWith("/api/")) {
            chain.doFilter(req, res);
            return;
        }
        long start = System.nanoTime();
        String trace = com.baomidou.mybatisplus.core.toolkit.IdWorker.getIdStr();
        MDC.put("traceId", trace);
        res.setHeader("X-Trace-Id", trace);
        res.setHeader("X-Time-Zone", java.time.ZoneId.systemDefault().getId());
        boolean complete = false;
        try {
            chain.doFilter(req, res);
            complete = true;
        } finally {
            try {
                int ms = (int) ((System.nanoTime() - start) / 1_000_000L);
                int status = complete ? res.getStatus() : 500;
                int kind = operation(path);
                int reason = status >= 400 ? 1 : ms >= slow ? 2 : kind == 1 ? 3 :
                        kind == 2 && ThreadLocalRandom.current().nextDouble() < sample ? 4 : 0;
                String actor = (String) req.getAttribute("snapbuy.actor");
                if (reason != 0) {
                    var row = new ApiLog();
                    row.route = path.matches("/api/[a-z/-]{1,145}") ? path : "/api/unknown";
                    row.httpStatus = status;
                    row.operation = kind;
                    row.costMs = ms;
                    row.resultCode = status >= 400 ? status : 0;
                    row.recordReason = reason;
                    writer.record(row, actor);
                }
                if (status >= 500) {
                    var row = new ErrorLog();
                    row.source = 1;
                    row.errorCode = "HTTP_" + status;
                    row.safeSummary = "请求处理异常";
                    var ex = (Throwable) req.getAttribute("snapbuy.error");
                    if (ex != null) {
                        row.errorType = ex.getClass().getName();
                        var frames = java.util.Arrays.stream(ex.getStackTrace())
                                .filter(f -> f.getClassName().startsWith("com.snapbuy.")).limit(10)
                                .map(Object::toString).toList();
                        row.location = frames.isEmpty() ? null : frames.get(0);
                        row.stackExcerpt = String.join("\n", frames);
                    }
                    writer.record(row, actor);
                }
            } finally { MDC.remove("traceId"); }
        }
    }
}

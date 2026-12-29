package com.snapbuy.modules.log.service;

import com.snapbuy.core.persistence.AuditedEntity;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonUnwrapped;
import jakarta.validation.constraints.*;
import java.time.Instant;
import java.util.List;

public interface LogQueryService {
    record Query(@Min(1) @Max(100000) int page, @Min(1) @Max(50) int size,
                 @Size(max=64) String traceId, @com.snapbuy.common.RecordId String actorId,
                 Instant start, Instant end,
                 @Size(max=40) String accountMask, @Min(0) @Max(1) Integer result,
                 @Size(max=160) String route, @Min(100) @Max(599) Integer httpStatus, @Min(0) Integer minCostMs,
                 @Min(1) Integer module, @Min(1) Integer action, @Size(max=19) String targetNo,
                 @Size(max=180) String errorType, @Size(max=256) String location) {}
    record Entry(@JsonUnwrapped @JsonIgnoreProperties({"createdAt", "updatedAt"}) AuditedEntity data,
                 Instant createdAt, Instant updatedAt) {}
    record Result(List<Entry> items, long total) {}
    Result page(String type, Query query);
    Entry detail(String type, String id);
}

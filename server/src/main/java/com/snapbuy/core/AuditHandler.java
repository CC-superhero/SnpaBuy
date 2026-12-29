package com.snapbuy.core;

import com.snapbuy.core.persistence.AuditedEntity;
import com.snapbuy.modules.benefit.entity.PointsLedger;
import com.snapbuy.modules.log.entity.DiagnosticEvent;
import com.snapbuy.modules.system.entity.UserAccount;

import com.baomidou.mybatisplus.core.handlers.MetaObjectHandler;
import com.snapbuy.core.secure.utils.SecureUtil;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import org.apache.ibatis.reflection.MetaObject;
import org.springframework.stereotype.Component;

@Component
public class AuditHandler implements MetaObjectHandler {
    @Override
    public void insertFill(MetaObject meta) {
        if (meta.getOriginalObject() instanceof AuditedEntity row) {
            if (row instanceof DiagnosticEvent && row.getUpdatedAt() != null) return;
            // 合批流水在服务层逐买家指定操作者，不能使用合批线程的上下文。
            if (row instanceof PointsLedger && row.getUpdatedAt() != null) return;
            String actor = SecureUtil.getUserId();
            if (row instanceof UserAccount account && actor == null && "USER".equals(account.getRole()))
                actor = account.getId();
            row.onInsert(actor, LocalDateTime.now().truncatedTo(ChronoUnit.MICROS));
        }
    }

    @Override
    public void updateFill(MetaObject meta) {
        if (meta.getOriginalObject() instanceof AuditedEntity row) {
            var now = LocalDateTime.now().truncatedTo(ChronoUnit.MICROS);
            if (row.getUpdatedAt() != null && !now.isAfter(row.getUpdatedAt()))
                now = row.getUpdatedAt().plus(1, ChronoUnit.MICROS);
            row.onUpdate(SecureUtil.getUserId(), now);
        }
    }
}

package com.snapbuy.modules.operation.service.impl;

import com.snapbuy.core.Codes.AuditAction;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.operation.entity.AdminOperation;
import com.snapbuy.modules.system.entity.UserAccount;
import com.snapbuy.modules.operation.mapper.AdminOperationRepository;
import com.snapbuy.modules.auth.service.CurrentUserService;
import com.snapbuy.modules.operation.service.OperationLogService;
import java.util.List;
import com.snapbuy.core.logging.DiagnosticWriter;
import org.springframework.stereotype.Service;

@Service
public class OperationLogServiceImpl implements OperationLogService {
    private final CurrentUserService current;
    private final AdminOperationRepository operations;

    private final DiagnosticWriter diagnostics;

    public OperationLogServiceImpl(DiagnosticWriter diagnostics, CurrentUserService current, AdminOperationRepository operations) {
        this.diagnostics = diagnostics;
        this.current = current;
        this.operations = operations;
    }

    @Override
    public List<Views.OperationView> operations() {
        current.requireAdmin(); return operations.findTop100ByOrderByCreatedAtDesc().stream()
                .map(OperationLogServiceImpl::operationView).toList();
    }

    private static Views.OperationView operationView(AdminOperation row) {
        String targetId = row.getTargetId();
        String detail = row.getDetail();
        return new Views.OperationView(row.getId(), row.getTargetType(), targetId, row.getOperatorName(), row.getAction(), detail, row.getCreatedAt());
    }

    @Override
    public void log(UserAccount actor, String targetId, AuditAction action, String detail) {
        AdminOperation row = new AdminOperation(); row.setOperatorId(actor.getId()); row.setOperatorName(actor.getNickname());
        row.setTargetId(targetId); row.setAction(action); row.setTargetType(action.targetType()); row.setDetail(detail); operations.insert(row);
        diagnostics.business(2 + action.targetType(), 100 + action.getValue(), targetId, actor.getId());
    }
}

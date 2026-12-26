package com.snapbuy.service.impl;

import com.snapbuy.dto.Views;
import com.snapbuy.entity.AdminOperation;
import com.snapbuy.entity.UserAccount;
import com.snapbuy.repository.AdminOperationRepository;
import com.snapbuy.service.CurrentUserService;
import com.snapbuy.service.OperationLogService;
import java.util.List;
import org.springframework.stereotype.Service;

@Service
public class OperationLogServiceImpl implements OperationLogService {
    private final CurrentUserService current;
    private final AdminOperationRepository operations;

    public OperationLogServiceImpl(CurrentUserService current, AdminOperationRepository operations) {
        this.current = current;
        this.operations = operations;
    }

    @Override
    public List<Views.OperationView> operations() {
        current.requireAdmin(); return operations.findTop100ByOrderByCreatedAtDesc().stream()
                .map(OperationLogServiceImpl::operationView).toList();
    }

    private static Views.OperationView operationView(AdminOperation row) {
        Long targetId = row.getTargetId();
        String detail = row.getDetail();
        if (targetId == null) {
            // 旧记录仅在详情中保存用户或库存编号，读取时分列展示。
            var legacy = java.util.regex.Pattern.compile("^(?:用户|库存) ID ([0-9]+)[:，]?").matcher(detail);
            if (legacy.find()) {
                targetId = Long.valueOf(legacy.group(1));
                detail = detail.substring(legacy.end()).replaceFirst("，接收用户 ID [0-9]+", "");
                if (detail.isBlank()) detail = row.getAction();
            }
        }
        return new Views.OperationView(row.getId(), targetId, row.getOperatorName(), row.getAction(), detail, row.getCreatedAt());
    }

    @Override
    public void log(UserAccount actor, Long targetId, String action, String detail) {
        AdminOperation row = new AdminOperation(); row.setOperatorId(actor.getId()); row.setOperatorName(actor.getNickname());
        row.setTargetId(targetId); row.setAction(action); row.setDetail(detail); operations.insert(row);
    }
}

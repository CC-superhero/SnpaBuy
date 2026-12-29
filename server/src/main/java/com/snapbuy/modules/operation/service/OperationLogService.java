package com.snapbuy.modules.operation.service;

import com.snapbuy.core.Codes.AuditAction;
import com.snapbuy.common.dto.Views;
import com.snapbuy.modules.system.entity.UserAccount;
import java.util.List;

public interface OperationLogService {
    List<Views.OperationView> operations();

    void log(UserAccount actor, String targetId, AuditAction action, String detail);
}

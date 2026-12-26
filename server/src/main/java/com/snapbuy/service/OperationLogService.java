package com.snapbuy.service;

import com.snapbuy.dto.Views;
import com.snapbuy.entity.UserAccount;
import java.util.List;

public interface OperationLogService {
    List<Views.OperationView> operations();

    void log(UserAccount actor, Long targetId, String action, String detail);
}

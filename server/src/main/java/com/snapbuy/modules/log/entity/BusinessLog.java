package com.snapbuy.modules.log.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_log_business")
public class BusinessLog extends DiagnosticEvent {
    public int module;
    public int action;
    public int targetType;
    public String targetNo;
    public Integer fromState;
    public Integer toState;
    public String batchId;
}

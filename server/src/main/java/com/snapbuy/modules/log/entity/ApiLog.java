package com.snapbuy.modules.log.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_log_api")
public class ApiLog extends DiagnosticEvent {
    public String route;
    public int operation;
    public int httpStatus;
    public int resultCode;
    public int costMs;
    public int recordReason;
}

package com.snapbuy.modules.log.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName("sys_log_error")
public class ErrorLog extends DiagnosticEvent {
    public int source;
    public String errorType;
    public String errorCode;
    public String location;
    public String safeSummary;
    public String stackExcerpt;
}

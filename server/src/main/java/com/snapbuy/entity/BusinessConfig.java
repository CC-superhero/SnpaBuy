package com.snapbuy.entity;

import com.baomidou.mybatisplus.annotation.*;

@TableName(value = "business_config")
public class BusinessConfig {
    @TableId(type = IdType.INPUT) private String configKey;
    private String configValue;

    protected BusinessConfig() { }
    public BusinessConfig(String configKey, String configValue) { this.configKey = configKey; this.configValue = configValue; }
    public String getConfigKey() { return configKey; }
    public String getConfigValue() { return configValue; }
    public void setConfigValue(String configValue) { this.configValue = configValue; }
}

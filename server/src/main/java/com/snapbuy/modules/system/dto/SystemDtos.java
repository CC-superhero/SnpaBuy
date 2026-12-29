package com.snapbuy.modules.system.dto;

import com.snapbuy.common.BusinessException;
import com.snapbuy.common.RecordId;
import com.snapbuy.modules.system.entity.SysMenu;
import jakarta.validation.constraints.*;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class SystemDtos {
    private SystemDtos() {}
    public record Key(@NotNull @RecordId String id) {}
    public record Remove(List<@NotNull @RecordId String> ids, Map<String, @NotNull @PositiveOrZero Integer> versions,
                         @RecordId String id, @PositiveOrZero Integer version) {
        public Map<String, Integer> targets() {
            // 兼容旧版单条请求，不允许两种格式混用。
            if (ids == null && versions == null && id != null && version != null) return Map.of(id, version);
            if (id != null || version != null || ids == null || ids.isEmpty() || versions == null || ids.size() != versions.size())
                throw new BusinessException("请为每条待删除记录提供对应版本");
            var targets = new LinkedHashMap<String, Integer>();
            for (String key : ids) {
                if (!versions.containsKey(key) || targets.put(key, versions.get(key)) != null)
                    throw new BusinessException("删除编号重复或缺少对应版本");
            }
            return targets;
        }
    }
    public record RoleEdit(@RecordId String id, @NotBlank @Pattern(regexp="[A-Z][A-Z0-9_]{1,47}") String code,
                           @NotBlank @Size(max=60) String name, @NotNull Boolean enabled, int version) {}
    public record MenuEdit(@RecordId String id, @RecordId String parentId, @NotBlank @Size(max=60) String name,
                           @Min(1) @Max(2) int side, int sort, @NotNull Boolean visible, @NotNull Boolean enabled, int version,
                           @Min(1) @Max(3) Integer kind, @Size(max=90) String code, @Size(max=80) String menuAlias,
                           @Size(max=80) String icon, @Size(max=255) String remark, @Size(max=80) String routePath) {}
    public record Grants(@NotNull @RecordId String id, @NotNull @Size(max=200) List<@NotNull @RecordId String> ids,
                         @NotBlank String version, @NotBlank @Size(max=120) String reason,
                         Boolean userAccess, Boolean adminAccess) {}
    public record Selection(List<String> ids, String version) {}
    public record RoleMenus(List<String> ids, String version, List<SysMenu> menus, List<String> lockedIds,
                            boolean userAccess, boolean adminAccess) {}
}

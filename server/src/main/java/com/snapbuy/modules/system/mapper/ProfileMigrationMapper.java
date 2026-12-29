package com.snapbuy.modules.system.mapper;

import com.snapbuy.modules.system.entity.UserAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface ProfileMigrationMapper {
    List<UserAccount> rawProfiles();
    int migrate(@Param("id") String id, @Param("fields") Map<String, String> fields);
}

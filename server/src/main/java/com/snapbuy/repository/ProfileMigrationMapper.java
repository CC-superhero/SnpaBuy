package com.snapbuy.repository;

import com.snapbuy.entity.UserAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import java.util.List;
import java.util.Map;

@Mapper
public interface ProfileMigrationMapper {
    List<UserAccount> rawProfiles();
    int migrate(@Param("id") Long id, @Param("fields") Map<String, String> fields);
}

package com.snapbuy.modules.auth.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.modules.auth.entity.AuthSession;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AuthSessionRepository extends EntityRepository<AuthSession> {
    String active(@Param("digest") String digest, @Param("now") java.time.LocalDateTime now);
    int rotate(@Param("row") AuthSession row, @Param("old") String old, @Param("now") java.time.LocalDateTime now);
    int revoke(@Param("user") String user, @Param("digest") String digest, @Param("actor") String actor);
}

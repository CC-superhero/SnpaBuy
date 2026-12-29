package com.snapbuy.modules.notice.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.notice.entity.Notice;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NoticeRepository extends EntityRepository<Notice> {
    default List<Notice> findByOwnerIdOrderByCreatedAtDesc(String ownerId) {
        return selectList(Wrappers.<Notice>lambdaQuery().eq(Notice::getOwnerId, ownerId)
                .orderByDesc(Notice::getCreatedAt, Notice::getId));
    }

    default Optional<Notice> findByIdAndOwnerId(String id, String ownerId) {
        return Optional.ofNullable(selectOne(Wrappers.<Notice>lambdaQuery().eq(Notice::getId, id).eq(Notice::getOwnerId, ownerId)));
    }
}

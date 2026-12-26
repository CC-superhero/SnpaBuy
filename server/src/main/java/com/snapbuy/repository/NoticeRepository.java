package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.entity.Notice;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface NoticeRepository extends EntityRepository<Notice> {
    default List<Notice> findByOwnerIdOrderByCreatedAtDesc(Long ownerId) {
        return selectList(Wrappers.<Notice>lambdaQuery().eq(Notice::getOwnerId, ownerId)
                .orderByDesc(Notice::getCreatedAt, Notice::getId));
    }

    default Optional<Notice> findByIdAndOwnerId(Long id, Long ownerId) {
        return Optional.ofNullable(selectOne(Wrappers.<Notice>lambdaQuery().eq(Notice::getId, id).eq(Notice::getOwnerId, ownerId)));
    }
}

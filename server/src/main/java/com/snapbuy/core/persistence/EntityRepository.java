package com.snapbuy.core.persistence;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import java.io.Serializable;
import java.util.Optional;

public interface EntityRepository<T> extends BaseMapper<T> {
    default Optional<T> findById(Serializable id) {
        return Optional.ofNullable(selectById(id));
    }
}

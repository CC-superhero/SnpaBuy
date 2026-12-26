package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.dto.Requests.CatalogFilter;
import com.snapbuy.entity.Product;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductRepository extends EntityRepository<Product> {
    default Optional<Product> lockById(Long id) {
        return Optional.ofNullable(selectOne(Wrappers.<Product>lambdaQuery().eq(Product::getId, id).last("FOR UPDATE")));
    }

    default Product save(Product row) {
        if (row.getId() == null) insert(row);
        else updateById(row);
        return row;
    }

    default List<Product> findByOnlineTrueOrderBySaleStartAtAsc() {
        return selectList(Wrappers.<Product>lambdaQuery().eq(Product::isOnline, true).orderByAsc(Product::getSaleStartAt));
    }

    default List<Product> live(LocalDateTime now) {
        return selectList(Wrappers.<Product>lambdaQuery().eq(Product::isOnline, true).gt(Product::getRemainingQuantity, 0)
                .le(Product::getSaleStartAt, now).orderByAsc(Product::getSaleStartAt, Product::getId));
    }

    default List<Product> findAllByOrderBySaleStartAtDesc() {
        return selectList(Wrappers.<Product>lambdaQuery().orderByDesc(Product::getSaleStartAt));
    }

    LocalDateTime nextStart(@Param("now") LocalDateTime now);

    Page<Product> searchOnline(Page<Product> page, @Param("filter") CatalogFilter filter, @Param("now") LocalDateTime now);
}

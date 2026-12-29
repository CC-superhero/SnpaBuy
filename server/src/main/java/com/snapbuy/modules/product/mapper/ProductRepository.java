package com.snapbuy.modules.product.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.baomidou.mybatisplus.core.toolkit.IdWorker;
import com.snapbuy.core.secure.utils.SecureUtil;
import com.snapbuy.common.BusinessException;
import org.springframework.transaction.annotation.Transactional;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.snapbuy.common.dto.Requests.CatalogFilter;
import com.snapbuy.modules.product.entity.Product;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface ProductRepository extends EntityRepository<Product> {
    Product load(@Param("id") String id, @Param("lock") boolean lock);

    @Override
    default Optional<Product> findById(java.io.Serializable id) {
        return Optional.ofNullable(load(id.toString(), false));
    }

    default Optional<Product> lockById(String id) {
        return Optional.ofNullable(load(id, true));
    }

    int insertVersion(@Param("row") Product row, @Param("actor") String actor);
    int retire(@Param("id") String id, @Param("actor") String actor);

    @Transactional
    default Product save(Product row) {
        if (row.getId() == null) insert(row);
        row.setCurrentVersionId(IdWorker.getIdStr());
        if (insertVersion(row, SecureUtil.getUserId()) != 1 || updateById(row) != 1)
            throw new BusinessException("商品版本保存失败");
        return row;
    }

    List<Product> findByOnlineTrueOrderBySaleStartAtAsc();
    List<Product> live(@Param("now") LocalDateTime now);
    List<Product> findAllByOrderBySaleStartAtDesc();

    LocalDateTime nextStart(@Param("now") LocalDateTime now);

    Page<Product> searchOnline(Page<Product> page, @Param("filter") CatalogFilter filter, @Param("now") LocalDateTime now);
}

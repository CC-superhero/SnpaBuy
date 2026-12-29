package com.snapbuy.modules.operation.mapper;

import com.snapbuy.common.dto.Views;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SpendingMapper {
    void add(@Param("amounts") Map<String,BigDecimal> amounts);
    BigDecimal total();
    List<Views.UserSpending> ranking();
    long mismatchedBuyers();
}

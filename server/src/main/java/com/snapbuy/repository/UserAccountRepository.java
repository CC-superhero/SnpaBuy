package com.snapbuy.repository;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.dto.UserListRow;
import com.snapbuy.entity.UserAccount;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserAccountRepository extends EntityRepository<UserAccount> {
    default Optional<UserAccount> lockById(Long id) {
        return Optional.ofNullable(selectOne(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getId, id).last("FOR UPDATE")));
    }

    default UserAccount save(UserAccount row) {
        if (row.getId() == null) insert(row);
        else updateById(row);
        return row;
    }

    default Optional<UserAccount> findByPhone(String value) {
        return Optional.ofNullable(selectOne(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getPhone, value)));
    }

    default Optional<UserAccount> findByInviteCode(String value) {
        return Optional.ofNullable(selectOne(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getInviteCode, value)));
    }

    List<UserListRow> searchUsers(@Param("inviterId") Long inviterId, @Param("keyword") String keyword,
                                  @Param("nickname") String nickname, @Param("phone") String phone,
                                  @Param("status") String status);

    List<Long> inviterIds(@Param("ids") List<Long> ids);
}

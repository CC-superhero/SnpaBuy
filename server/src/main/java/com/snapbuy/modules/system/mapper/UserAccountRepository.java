package com.snapbuy.modules.system.mapper;

import com.snapbuy.core.persistence.EntityRepository;

import com.snapbuy.core.Codes.*;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.snapbuy.modules.system.dto.UserListRow;
import com.snapbuy.modules.system.entity.UserAccount;
import java.util.List;
import java.util.Optional;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface UserAccountRepository extends EntityRepository<UserAccount> {
    @org.apache.ibatis.annotations.Select("""
        select count(*) total_users, count(case when status=1 then 1 end) active_users,
               count(case when status=2 then 1 end) banned_users,
               count(case when status=3 then 1 end) deleted_users
        from user_accounts where is_delete = 0
        """)
    com.snapbuy.common.dto.Views.UserComposition composition();

    @org.apache.ibatis.annotations.Select("select coalesce(sum(points),0) from user_accounts where is_delete = 0")
    java.math.BigDecimal totalPoints();
    UserAccount account(@Param("id") String id, @Param("phone") String phone, @Param("lock") boolean lock);
    List<UserAccount> activeAccounts(@Param("ids") java.util.Set<String> ids);
    String lockAdminRole();

    @Override
    default Optional<UserAccount> findById(java.io.Serializable id) {
        return Optional.ofNullable(account(id.toString(), null, false));
    }

    default Optional<UserAccount> lockById(String id) {
        return Optional.ofNullable(account(id, null, true));
    }

    default UserAccount save(UserAccount row) {
        if (row.getId() == null) insert(row);
        else updateById(row);
        return row;
    }

    default Optional<UserAccount> findByPhone(String value) {
        return Optional.ofNullable(account(null, value, false));
    }

    default Optional<UserAccount> findByInviteCode(String value) {
        return Optional.ofNullable(selectOne(Wrappers.<UserAccount>lambdaQuery().eq(UserAccount::getInviteCode, value)));
    }

    List<UserListRow> searchUsers(@Param("inviterId") String inviterId, @Param("keyword") String keyword,
                                  @Param("nickname") String nickname, @Param("phone") String phone,
                                  @Param("status") AccountState status);

    List<String> inviterIds(@Param("ids") List<String> ids);
}

package com.snapbuy;

import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.io.ClassPathResource;
import org.springframework.core.io.FileSystemResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import org.springframework.security.crypto.password.PasswordEncoder;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(properties = {
        "spring.datasource.url=jdbc:h2:mem:seedReference;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "snapbuy.redis.enabled=false", "snapbuy.sms.mode=local"
})
class RebuildSqlTests {
    @Autowired JdbcTemplate reference;
    @Autowired PasswordEncoder passwords;

    @Test
    void manualRebuildMatchesBootSchemaAndGrants() throws Exception {
        var script = new FileSystemResource("../scripts/sql/rebuild.sql");
        var schema = new ClassPathResource("schema.sql").getContentAsString(StandardCharsets.UTF_8);
        assertThat(script.getContentAsString(StandardCharsets.UTF_8).replace("\r\n", "\n"))
                .contains(schema.strip().replace("\r\n", "\n"));

        // 只在独立的匿名内存库执行删表脚本，绝不使用应用数据源。
        try (var db = new SingleConnectionDataSource("jdbc:h2:mem:;MODE=MySQL", "sa", "", true)) {
            var sql = new ResourceDatabasePopulator(false, false, "UTF-8", script);
            var rebuilt = new JdbcTemplate(db);
            sql.execute(db);
            rebuilt.update("update user_accounts set nickname='changed'");
            sql.execute(db);
            var hash = rebuilt.queryForObject("""
                    select password_hash from user_accounts where phone='13800000000' and nickname='系统管理员'
                    and invite_code='SNAPADMIN' and status=1 and is_delete=0
                    """, String.class);
            assertThat(passwords.matches("SnapBuy@123", hash)).isTrue();
            String grants = """
                    select r.code as role_code, r.user_access, r.admin_access, m.code, p.code as parent_code, m.side, m.kind,
                           m.name, m.route_key, m.sort, m.visible
                    from user_accounts u join sys_user_role ur on ur.user_id=u.id
                    join sys_role r on r.id=ur.role_id join sys_role_menu rm on rm.role_id=r.id
                    join sys_menu m on m.id=rm.menu_id left join sys_menu p on p.id=m.parent_id
                    where u.invite_code='SNAPADMIN' and r.enabled and m.enabled
                    and u.is_delete=0 and ur.is_delete=0 and r.is_delete=0 and rm.is_delete=0 and m.is_delete=0
                    order by r.code,m.code
                    """;
            assertThat(rebuilt.queryForList(grants)).isNotEmpty().isEqualTo(reference.queryForList(grants));
            String config = "select config_key,config_value from business_config where is_delete=0 order by config_key";
            assertThat(rebuilt.queryForList(config)).isEqualTo(reference.queryForList(config));
            rebuilt.execute("alter table sys_role drop column user_access");
            rebuilt.execute("alter table sys_role drop column admin_access");
            rebuilt.update("insert into sys_role(id,code,name,builtin,enabled,version) values('1','OPS','运营',false,true,0),('2','NONE','未授权',false,true,0)");
            rebuilt.update("insert into sys_role_menu(id,role_id,menu_id) select '3','1',id from sys_menu where code='order:read'");
            rebuilt.update("""
                    insert into sys_menu(id,side,kind,code,name,sort,visible,enabled,version) values
                    ('4',2,1,'GROUP_A','交易',0,true,true,0),('5',2,1,'GROUP_B','停用',0,true,false,0)
                    """);
            rebuilt.update("update sys_menu set parent_id='4' where code='order:read'");
            rebuilt.update("update sys_menu set parent_id='5' where code='product:read'");
            rebuilt.update("insert into sys_role_menu(id,role_id,menu_id) select '6','2',id from sys_menu where code='product:read'");
            new ResourceDatabasePopulator(new FileSystemResource("../scripts/sql/upgrade-role-access.sql")).execute(db);
            rebuilt.update("update sys_menu set parent_id=null where parent_id in ('4','5')");
            assertThat(rebuilt.queryForList(grants)).isEqualTo(reference.queryForList(grants));
            assertThat(rebuilt.queryForList("select code from sys_role where admin_access=true", String.class))
                    .containsExactlyInAnyOrder("ADMIN", "OPS");
            assertThat(rebuilt.queryForList("select code from sys_role where user_access=true", String.class))
                    .containsExactlyInAnyOrder("ADMIN", "USER");

            // 旧库升级日志目录：四个日志页从顶级移入“日志”，管理员授权自动补齐且不重复。
            rebuilt.update("delete from sys_role_menu where menu_id='2137678670600000001'");
            rebuilt.update("delete from sys_menu where code='log:menu'");
            rebuilt.update("update sys_menu set parent_id=null, route_key='AdminLoginLog' where code='login-log:read'");
            new ResourceDatabasePopulator(new FileSystemResource("../scripts/sql/upgrade-log-menu.sql")).execute(db);
            new ResourceDatabasePopulator(new FileSystemResource("../scripts/sql/upgrade-log-menu.sql")).execute(db);
            assertThat(rebuilt.queryForList("""
                    select m.code from sys_menu m join sys_menu p on p.id=m.parent_id
                    where p.code='log:menu' and m.is_delete=0 order by m.sort
                    """, String.class)).containsExactly("login-log:read","log-api:read","log-business:read","log-error:read");
            assertThat(rebuilt.queryForObject("""
                    select count(*) from sys_role_menu rm join sys_role r on r.id=rm.role_id join sys_menu m on m.id=rm.menu_id
                    where r.code='ADMIN' and m.code='log:menu' and rm.is_delete=0
                    """, Integer.class)).isOne();
            assertThat(rebuilt.queryForObject("select count(*) from sys_menu where code='log:menu' and is_delete=0", Integer.class)).isOne();
        }
    }
}

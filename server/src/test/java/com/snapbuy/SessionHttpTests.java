package com.snapbuy;

import com.snapbuy.core.Codes.*;

import com.fasterxml.jackson.databind.*;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.time.*;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.assertj.core.api.Assertions.assertThat;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "spring.datasource.url=jdbc:h2:mem:httpv2;MODE=MySQL;DB_CLOSE_DELAY=-1",
        "server.address=127.0.0.1", "snapbuy.sms.mode=local", "snapbuy.redis.enabled=false",
        "snapbuy.admin.phone=13800000000", "snapbuy.admin.password=SnapBuy@123"
})
class SessionHttpTests {
    @LocalServerPort int port;
    @Autowired ObjectMapper json;
    @Autowired JdbcTemplate jdbc;

    private JsonNode post(String path, Object data, String token) throws Exception {
        var cmd = new ProcessBuilder("curl", "--silent", "--show-error", "--max-time", "8",
                "-X", "POST", "-H", "Content-Type: application/json", "--config", "-", "-w", "\n%{http_code}",
                "http://127.0.0.1:" + port + "/api/" + path);
        var process = cmd.start();
        try (var input = process.getOutputStream()) {
            if (token != null) input.write(("header = \"Authorization: Bearer " + token + "\"\n").getBytes(StandardCharsets.UTF_8));
            input.write(("data-binary = " + json.writeValueAsString(json.writeValueAsString(data)) + "\n")
                    .getBytes(StandardCharsets.UTF_8));
        }
        String response = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (process.waitFor() != 0) throw new IOException("curl failed: " + path);
        int split = response.lastIndexOf('\n');
        int status = Integer.parseInt(response.substring(split + 1));
        if (status >= 400) return json.getNodeFactory().numberNode(status);
        var body = json.readTree(response.substring(0, split));
        if (body == null) return json.nullNode();
        assertThat(body.path("code").asInt()).as(path).isZero();
        return body.path("data");
    }

    @Test
    void logRangesAndDetailsReferToTheSameInstantAcrossMidnight() throws Exception {
        String admin = post("auth/login", Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        var zone = ZoneId.systemDefault();
        var at = LocalDate.now(zone).atStartOfDay(zone).toInstant();
        var utc = LocalDateTime.ofInstant(at, ZoneOffset.UTC);
        var local = LocalDateTime.ofInstant(at, ZoneId.systemDefault());
        String trace = "log-midnight";
        jdbc.update("insert into auth_login_log(id,trace_id,event,result,created_at,updated_at) values (?,?,1,1,?,?)",
                "1800000000000000000", trace, local, local);
        for (String table : java.util.List.of("sys_log_api","sys_log_business","sys_log_error")) {
            jdbc.update("insert into " + table + "(id,event_id,trace_id,environment,created_at,updated_at) values (?,?,?,'test',?,?)",
                    "1800000000000000001", "1800000000000000001", trace, utc, utc);
        }
        for (String path : java.util.List.of("login-logs","logs/api","logs/business","logs/error")) {
            String base = "admin/system/" + path;
            var result = post(base + "/page", Map.of("page",1,"size",10,"traceId",trace,
                    "start",local.toString(),"end",at.plusSeconds(1).toString()), admin);
            assertThat(result.path("total").asInt()).as(path).isOne();
            var row = result.at("/items/0");
            assertThat(Instant.parse(row.path("createdAt").asText())).isEqualTo(at);
            assertThat(OffsetDateTime.parse(row.path("createdAt").asText())).isEqualTo(at.atZone(zone).toOffsetDateTime());
            assertThat(OffsetDateTime.parse(row.path("createdAt").asText()).getOffset()).isEqualTo(zone.getRules().getOffset(at));
            var earlier = post(base + "/page", Map.of("page",1,"size",10,"traceId",trace,
                    "start",at.minusSeconds(1).toString(),"end",at.toString()), admin);
            assertThat(earlier.path("total").asInt(-1)).isZero();
            if (path.startsWith("logs/")) {
                var detail = post(base + "/detail", Map.of("id",row.get("id")), admin);
                assertThat(detail.get("createdAt")).isEqualTo(row.get("createdAt"));
                assertThat(Instant.parse(detail.path("updatedAt").asText())).isEqualTo(at);
            }
        }
        post("auth/logout", Map.of(), admin);
    }

    @Test
    void roleAndMenuBatchesRollBackRecordsGrantsAndAuditOnFailure() throws Exception {
        var admin = post("auth/login", Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String roles = "admin/system/roles/", menus = "admin/system/menus/";
        var roleIds = new java.util.ArrayList<String>();
        var menuIds = new java.util.ArrayList<String>();
        for (String code : List.of("BATCH_A", "BATCH_B")) {
            roleIds.add(post(roles+"save", Map.of("name",code,"code",code,"enabled",1),admin).get("id").asText());
            menuIds.add(post(menus+"save", Map.of("name",code,"code",code,"side",2,"kind",1,"visible",1,"enabled",1),
                    admin).get("id").asText());
        }
        String role = roleIds.get(0), menu = menuIds.get(0);
        post(roles+"grant", Map.of("id",role,"ids",List.of(menu),"version","1","reason","批量删除测试",
                "userAccess",0,"adminAccess",1),admin);
        String link = "select count(*) from sys_role_menu where role_id=? and menu_id=? and is_delete=0";
        assertThat(jdbc.queryForObject(link,Integer.class,role,menu)).isOne();
        String builtin = jdbc.queryForObject("select id from sys_role where code='ADMIN'",String.class);
        assertThat(post(roles+"remove",Map.of("ids",List.of(role,builtin),"versions",Map.of(role,2,builtin,0)),admin)
                .asInt()).isEqualTo(400);
        assertThat(post(menus+"remove",Map.of("ids",menuIds,"versions",Map.of(menu,1,menuIds.get(1),0)),admin)
                .asInt()).isEqualTo(409);
        assertThat(jdbc.queryForObject(link,Integer.class,role,menu)).isOne();
        assertThat(jdbc.queryForObject("select count(*) from admin_operations where target_id in (?,?) and detail like '删除%'",
                Integer.class,role,menu)).isZero();
        assertThat(post(roles+"remove",Map.of("ids",List.of(),"versions",Map.of()),admin).asInt()).isEqualTo(400);
        assertThat(post(roles+"remove",Map.of("ids",roleIds,"versions",Map.of(role,2)),admin).asInt()).isEqualTo(400);
        assertThat(post(roles+"remove",Map.of("ids",List.of(role,role),"versions",Map.of(role,2,roleIds.get(1),1)),
                admin).asInt()).isEqualTo(400);
        post(menus+"remove",Map.of("ids",menuIds,"versions",Map.of(menu,1,menuIds.get(1),1)),admin);
        assertThat(jdbc.queryForObject(link,Integer.class,role,menu)).isZero();
        post(roles+"remove",Map.of("ids",roleIds,"versions",Map.of(role,2,roleIds.get(1),1)),admin);
        assertThat(jdbc.queryForObject("select count(*) from sys_role where id in (?,?) and is_delete=1",
                Integer.class,role,roleIds.get(1))).isEqualTo(2);
        assertThat(jdbc.queryForObject("select count(*) from sys_menu where id in (?,?) and is_delete=1",
                Integer.class,menu,menuIds.get(1))).isEqualTo(2);
        post("auth/logout",Map.of(),admin);
    }

    @Test
    void customEditsKeepGrantsAndRejectConflictingMoves() throws Exception {
        String admin = post("auth/login",Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String roles = "admin/system/roles/", save = "admin/system/menus/save";
        var role = post(roles+"save",Map.of("code","EDIT_A","name","测试","enabled",1),admin);
        var row = new java.util.HashMap<String,Object>(Map.of("kind",2,"code","edittest","side",2,
                "name","测试页","routePath","/admin/edittest","visible",1,"enabled",1));
        var page = post(save,row,admin);
        String id = page.get("id").asText(), roleId = role.get("id").asText();
        post(roles+"grant",Map.of("id",roleId,"ids",List.of(id),"version","1","reason","编辑测试",
                "userAccess",0,"adminAccess",1),admin);
        var edited = post(roles+"save",Map.of("id",roleId,"code","EDIT_B","name","新名称","enabled",1,"version",2),admin);
        assertThat(edited.path("code").asText()).isEqualTo("EDIT_B");
        assertThat(post(roles+"save",Map.of("id",roleId,"code","ADMIN","name","重复","enabled",1,"version",3),admin)
                .asInt()).isEqualTo(400);
        row.put("id",id);
        row.put("version",1);
        row.put("code","renamed");
        assertThat(post(save,row,admin).path("code").asText()).isEqualTo("page:renamed");
        assertThat(post(save,row,admin).asInt()).isEqualTo(409);
        assertThat(post(save,Map.of("kind",2,"code","renamed","side",2,"name","重复编号",
                "routePath","/admin/another","visible",1,"enabled",1),admin).asInt()).isEqualTo(400);
        assertThat(post(roles+"grants",Map.of("id",roleId),admin).at("/ids/0").asText()).isEqualTo(id);
        row.put("version",2);
        row.put("kind",1);
        row.remove("routePath");
        assertThat(post(save,row,admin).asInt()).isEqualTo(400);
        post(roles+"grant",Map.of("id",roleId,"ids",List.of(),"version","3","reason","解除测试授权"),admin);
        row.put("side",1);
        assertThat(post(save,row,admin).path("code").asText()).isEqualTo("dir:renamed");
        assertThat(jdbc.queryForObject("select route_key from sys_menu where id=?",String.class,id)).isNull();
        var child = post(save,Map.of("kind",3,"parentId",id,"name","子项","code","childedit","side",1,"visible",0,"enabled",1),admin);
        row.put("version",3);
        row.put("side",2);
        assertThat(post(save,row,admin).asInt()).isEqualTo(400);
        String parent = jdbc.queryForObject("select id from sys_menu where code='member:Order'",String.class);
        assertThat(post(save,Map.of("id",child.get("id"),"version",1,"parentId",parent,"kind",3,"name","移动",
                "side",1,"code","moved","visible",0,"enabled",1),admin).path("code").asText()).isEqualTo("member:custom:moved");
        row.put("id",parent);
        row.put("version",jdbc.queryForObject("select version from sys_menu where id=?",Integer.class,parent));
        assertThat(post(save,row,admin).asInt()).isEqualTo(400);
        post("auth/logout",Map.of(),admin);
    }

    @Test
    void builtinConversionRequiresReleasedGrantsAndAFreeRoute() throws Exception {
        String admin = post("auth/login",Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String roles = "admin/system/roles/", save = "admin/system/menus/save";
        String id = "1800000000000000201";
        jdbc.update("insert into sys_menu(id,side,kind,code,name,route_key,sort,visible,enabled,version) " +
                "values(?,2,2,'sample:read','示例','Sample',1,true,true,0)",id);
        String role = post(roles+"save",Map.of("code","MENU_SAMPLE","name","示例角色","enabled",1),admin).get("id").asText();
        post(roles+"grant",Map.of("id",role,"ids",List.of(id),"version","1","reason","测试绑定",
                "userAccess",0,"adminAccess",1),admin);
        var data = new java.util.HashMap<String,Object>(Map.of("id",id,"side",2,"kind",2,"code","sample:read",
                "name","新名称","sort",12,"visible",1,"enabled",1,"version",0));
        var renamed = post(save,data,admin);
        assertThat(renamed.path("routeKey").asText()).isEqualTo("Sample");
        assertThat(renamed.path("code").asText()).isEqualTo("sample:read");
        data.put("version",1);
        data.put("parentId",jdbc.queryForObject("select id from sys_menu where code='product:read'",String.class));
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        data.remove("parentId");
        data.put("kind",1);
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        data.put("kind",2);
        data.put("routePath","/admin/sample");
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        assertThat(post(roles+"grants",Map.of("id",role),admin).at("/ids/0").asText()).isEqualTo(id);
        post(roles+"grant",Map.of("id",role,"ids",List.of(),"version","2","reason","解除绑定"),admin);
        data.put("routePath","/admin/products");
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        data.put("routePath","/admin/sample");
        var page = post(save,data,admin);
        assertThat(page.path("routeKey").asText()).isEqualTo("/admin/sample");
        assertThat(page.path("code").asText()).isEqualTo("page:sample-read");

        String button = "1800000000000000202";
        jdbc.update("insert into sys_menu(id,parent_id,side,kind,code,name,sort,visible,enabled,version) " +
                "values(?,?,2,3,'sample:write','操作',1,false,true,0)",button,id);
        data.put("id",button);
        data.put("version",0);
        data.put("kind",1);
        data.put("side",1);
        data.put("code","reports");
        data.remove("routePath");
        var directory = post(save,data,admin);
        assertThat(directory.path("code").asText()).isEqualTo("dir:reports");
        assertThat(directory.path("side").asInt()).isEqualTo(1);
        assertThat(directory.path("kind").asInt()).isEqualTo(1);
        assertThat(jdbc.queryForObject("select parent_id from sys_menu where id=?",String.class,button)).isNull();
        for (String code : List.of("menu:read","member:UserHome")) {
            var required = jdbc.queryForMap("select id,version from sys_menu where code=?",code);
            data.put("id",required.get("id"));
            data.put("version",required.get("version"));
            data.put("code","blocked");
            assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        }
        post("auth/logout",Map.of(),admin);
    }

    @Test
    void configuredPagesRequireGrantsAndFollowRouteEdits() throws Exception {
        String admin = post("auth/login", Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String base = "admin/system/", save = base+"menus/save";
        var data = new java.util.HashMap<String,Object>(Map.of("side",2,"kind",2,"enabled",1,"visible",1,
                "name","销售报表","code","sales","routePath","/admin/reports/sales"));
        var page = post(save,data,admin);
        assertThat(page.path("routeKey").asText()).isEqualTo("/admin/reports/sales");
        assertThat(post("auth/context",Map.of(),admin).at("/access/pagePaths").isEmpty()).isTrue();
        data.put("code","other");
        for (var path : java.util.List.of("", "/admin/orders", "/admin/empty", "/user/test", "/admin/reports/SALES",
                "https://example.com", "/admin/../user", "/admin/a?b", "/admin//reports")) {
            data.put("routePath",path);
            assertThat(post(save,data,admin).asInt()).as(path).isEqualTo(400);
        }
        var role = jdbc.queryForObject("select id from sys_role where code='ADMIN'",String.class);
        var grants = post(base+"roles/grants",Map.of("id",role),admin);
        var ids = (com.fasterxml.jackson.databind.node.ArrayNode)grants.get("ids");
        ids.add(page.get("id"));
        post(base+"roles/grant",Map.of("id",role,"ids",ids,"version",grants.get("version"),"reason","报表授权"),admin);
        var access = post("auth/context",Map.of(),admin).get("access");
        assertThat(access.path("routes").toString()).contains("/admin/reports/sales");
        assertThat(access.path("permissions").toString()).contains("page:sales");
        data.put("id",page.get("id"));
        data.put("version",page.get("version"));
        data.put("code",page.get("code"));
        data.put("routePath","/admin/sales");
        data.put("visible",0);
        var edited = post(save,data,admin);
        access = post("auth/context",Map.of(),admin).get("access");
        assertThat(access.path("pagePaths").toString()).isEqualTo("[\"/admin/sales\"]");
        assertThat(access.path("routes").toString()).doesNotContain("/admin/sales");
        String pageId = page.get("id").asText();
        post(base+"menus/remove",Map.of("ids",List.of(pageId),"versions",Map.of(pageId,edited.get("version"))),admin);
        assertThat(post("auth/context",Map.of(),admin).at("/access/pagePaths").isEmpty()).isTrue();
    }

    @Test
    void nestedMenusAllowChildrenButButtonsAreTerminalAndRequireExplicitGrants() throws Exception {
        String admin = post("auth/login", Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String user = post("auth/register",Map.of("phone","13901010902","nickname","子菜单测试","password","snapbuy123",
                "verificationCode","123456","inviteCode","SNAPADMIN"),null).get("token").asText();
        String base = "admin/system/", save = base+"menus/save", remove = base+"menus/remove";
        String page = jdbc.queryForObject("select id from sys_menu where code='member:Order' and is_delete=0",String.class);
        var data = new java.util.HashMap<String,Object>(Map.of("side",1,"kind",1,"parentId",page,"enabled",1,"visible",1,
                "name","售后","code","service","menuAlias","afterSale","icon","Shop","remark","测试备注"));
        var first = post(save,data,admin);
        assertThat(first.path("code").asText()).isEqualTo("dir:service");
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        data.put("parentId",first.get("id"));
        data.put("code","detail");
        var second = post(save,data,admin);
        data.put("parentId",second.get("id"));
        data.put("code","export");
        data.put("kind",3);
        data.put("side",2);
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        data.put("side",1);
        var button = post(save,data,admin);
        String code = "member:custom:export";
        assertThat(button.path("code").asText()).isEqualTo(code);
        assertThat(post(base+"menus/tree",Map.of(),admin).toString()).contains("afterSale","测试备注","Shop");
        data.put("parentId",button.get("id"));
        data.put("code","child");
        for (int kind : new int[]{3, 1}) {
            data.put("kind",kind);
            assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        }
        data.put("parentId",second.get("id"));
        data.put("id",first.get("id"));
        data.put("version",first.get("version"));
        data.put("code",first.get("code"));
        assertThat(post(save,data,admin).asInt()).isEqualTo(400);
        assertThat(post(remove,data,admin).asInt()).isEqualTo(400);
        String childId = button.get("id").asText(), parentId = second.get("id").asText();
        assertThat(post(remove,Map.of("ids",List.of(childId,parentId),"versions",Map.of(childId,1,parentId,1)),admin)
                .asInt()).isEqualTo(400);
        assertThat(post("auth/context",Map.of(),user).at("/access/permissions").toString()).doesNotContain(code);
        String role = jdbc.queryForObject("select id from sys_role where code='USER' and is_delete=0",String.class);
        var grants = post(base+"roles/grants",Map.of("id",role),admin);
        var ids = (com.fasterxml.jackson.databind.node.ArrayNode)grants.get("ids");
        ids.add(button.get("id"));
        post(base+"roles/grant",Map.of("id",role,"ids",ids,"version",grants.get("version"),"reason","授权多级按钮"),admin);
        var access = post("auth/context",Map.of(),user).get("access");
        assertThat(access.get("permissions").toString()).contains(code);
        assertThat(access.get("home").asText()).isEqualTo("/user");
        assertThat(access.get("routes").toString()).doesNotContain(code,"afterSale");
        for (var node : java.util.List.of(button,second,first))
            post(remove,Map.of("id",node.get("id"),"version",node.get("version")),admin);
        assertThat(post("auth/context",Map.of(),user).at("/access/permissions").toString()).doesNotContain(code);
    }

    @Test
    void builtinMenuChangesApplyToActiveSessionsAndKeepRequiredAccess() throws Exception {
        String admin = post("auth/login", Map.of("phone","13800000000","password","SnapBuy@123"),null).get("token").asText();
        String user = post("auth/register",Map.of("phone","13901010901","nickname","菜单测试","password","snapbuy123",
                "verificationCode","123456","inviteCode","SNAPADMIN"),null).get("token").asText();
        String roles = "admin/system/roles/";
        for (String code : java.util.List.of("USER", "ADMIN")) {
            boolean member = code.equals("USER");
            String id = jdbc.queryForObject("select id from sys_role where code=?",String.class,code);
            var selection = post(roles+"grants", Map.of("id",id),admin);
            var original = selection.get("ids");
            var locked = selection.get("lockedIds");
            assertThat(locked.size()).isPositive();
            assertThat(selection.path("userAccess").asInt()).isEqualTo(1);
            assertThat(selection.path("adminAccess").asInt()).isEqualTo(member ? 0 : 1);
            var sides = new java.util.HashSet<Integer>();
            for (var menu : selection.get("menus")) {
                sides.add(menu.get("side").asInt());
                boolean required = member ? "member:UserHome".equals(menu.get("code").asText())
                        : java.util.Set.of("role:grant","menu:write","user:read","user-role:grant","session:revoke")
                        .contains(menu.get("code").asText());
                if (required) assertThat(locked).contains(menu.get("id"));
            }
            assertThat(sides).isEqualTo(member ? java.util.Set.of(1) : java.util.Set.of(1, 2));
            String version = selection.get("version").asText();
            assertThat(post(roles+"grant",Map.of("id",id,"ids",original,"version",version,"userAccess",1,
                    "adminAccess",member ? 1 : 0,"reason","变更内置终端"),admin).asInt()).isEqualTo(400);
            var change = new java.util.HashMap<String,Object>(Map.of("id",id,"ids",locked,"version",version,"reason","调整菜单"));
            change.put("ids", java.util.List.of());
            assertThat(post(roles+"grant",change,admin).asInt()).isEqualTo(400);
            if (member) {
                var invalid = new java.util.ArrayList<String>();
                locked.forEach(node -> invalid.add(node.asText()));
                invalid.add(jdbc.queryForObject("select id from sys_menu where code='dashboard:read'", String.class));
                change.put("ids", invalid);
                assertThat(post(roles+"grant",change,admin).asInt()).isEqualTo(400);
            }
            change.put("ids", locked);
            post(roles+"grant",change,admin);
            assertThat(post(roles+"grant",change,admin).asInt()).isEqualTo(409);
            if (member) {
                assertThat(post("auth/context",Map.of(),user).path("access").path("routes").toString()).isEqualTo("[\"UserHome\"]");
                for (String path : java.util.List.of("user/orders","user/warehouse","user/points","user/profile","user/messages","market/page"))
                    assertThat(post(path,Map.of(),user).asInt()).as(path).isEqualTo(403);
                assertThat(post("user/payments/pending",Map.of(),user).isArray()).isTrue();
                assertThat(post("user/coupons",Map.of(),user).isArray()).isTrue();
                assertThat(post("user/payments/reserve",Map.of("orderType",OrderKind.MARKETPLACE,"requestId","market-test",
                        "targetId",id,"expectedPrice",10,"quantity",1),user).asInt()).isEqualTo(403);
            } else {
                assertThat(post("admin/dashboard",Map.of(),admin).asInt()).isEqualTo(403);
                assertThat(post(roles+"list",Map.of(),admin).isArray()).isTrue();
            }
            change.put("version",post(roles+"grants",Map.of("id",id),admin).path("version").asText());
            change.put("ids",original);
            post(roles+"grant",change,admin);
        }
        assertThat(post("user/orders",Map.of(),user).has("items")).isTrue();
        assertThat(post("admin/dashboard",Map.of(),admin).isObject()).isTrue();
    }

    @Test
    void refreshRotatesAndRevokeClosesAllSessions() throws Exception {
        var first = post("auth/login", Map.of("phone", "13800000000", "password", "SnapBuy@123"), null);
        var admin = first.get("token").asText();
        var refresh = Map.of("refreshToken", first.get("refreshToken").asText());
        var rotated = post("auth/refresh", refresh, null);
        assertThat(post("auth/refresh", refresh, null).asInt()).isEqualTo(401);
        assertThat(post("auth/context", Map.of(), admin).asInt()).isIn(401, 403);
        admin = rotated.get("token").asText();
        var member = post("auth/register", Map.of("phone", "13901010900", "nickname", "新用户",
                "password", "snapbuy123", "verificationCode", "123456", "inviteCode", "SNAPADMIN"), null);
        String token = member.get("token").asText();
        var id = post("auth/context", Map.of(), token).path("user").path("id");
        assertThat(id.isTextual()).isTrue();
        assertThat(id.asText()).matches("[1-9][0-9]{17,18}");
        assertThat(post("admin/orders", Map.of(), token).asInt()).isEqualTo(403);
        var service = "admin/system/";
        var role = post(service + "roles/save", Map.of("name","客服","code","SUPPORT","enabled",1), admin);
        var orderPage = jdbc.queryForObject("select id from sys_menu where code='order:read'",String.class);
        assertThat(post(service + "roles/grant", Map.of("id",role.path("id"),"ids",java.util.List.of(orderPage),
                "userAccess",1,"adminAccess",0,"version","1","reason","未开通管理端"),admin).asInt()).isEqualTo(400);
        var binding = Map.of("id",role.path("id").asText(),"ids",java.util.List.of(orderPage),"version","1","reason","客服",
                "userAccess",0,"adminAccess",1);
        post(service + "roles/grant", binding, admin);
        assertThat(post(service + "roles/grant", binding, admin).asInt()).isEqualTo(409);
        var key = Map.of("id", id.asText());
        var assignment = post(service + "users/roles",key,admin);
        String memberId = assignment.path("ids").get(0).asText();
        String supportId = role.path("id").asText();
        assertThat(post(service+"users/grant", Map.of("id",id.asText(),"version",assignment.path("version").asText(),
                "reason","清空角色","ids",java.util.List.of()),admin).asInt()).isEqualTo(400);
        var grant = Map.of("id",id.asText(),"version",assignment.path("version").asText(),"reason","分配客服",
                "ids",java.util.List.of(role.path("id").asText()));
        post(service + "users/grant",grant,admin);
        var firstAccess = post("auth/context",key,token).path("access");
        assertThat(firstAccess.path("roles").toString()).isEqualTo("[\"SUPPORT\"]");
        assertThat(firstAccess.path("userAccess").asInt()).isZero();
        assertThat(firstAccess.path("adminAccess").asInt()).isOne();
        for (var path : java.util.List.of("user/orders","user/coupons","user/payments/reserve","user/products/purchase","market"))
            assertThat(post(path,Map.of(),token).asInt()).as(path).isEqualTo(403);
        var renewed = post("auth/refresh",Map.of("refreshToken",member.path("refreshToken").asText()),null);
        assertThat(renewed.at("/access/userAccess").asInt()).isZero();
        token = renewed.path("token").asText();
        assertThat(post(service+"roles/save",Map.of("id",supportId,"code","SUPPORT","name","客服","enabled",0,
                "version",2),admin).asInt()).isEqualTo(400);
        assertThat(post(service+"roles/grant", Map.of("id",supportId,"ids",java.util.List.of(),"userAccess",0,
                "adminAccess",0,"version","2","reason","关闭最后一个终端"),admin).asInt()).isEqualTo(400);
        assertThat(post("auth/context",key,token).path("access").path("home").asText()).isEqualTo("/admin/orders");
        assertThat(post("admin/orders",Map.of(),token).has("items")).isTrue();
        assertThat(post("admin/users",Map.of(),token).asInt()).isEqualTo(403);
        assertThat(post(service + "roles/list",Map.of(),token).asInt()).isEqualTo(403);
        var single = post(service+"users/roles",key,admin);
        post(service+"users/grant",Map.of("id",id.asText(),"version",single.path("version").asText(),
                "ids",java.util.List.of(memberId,supportId),"reason","恢复用户端"),admin);
        assertThat(post("auth/context",key,token).at("/access/userAccess").asInt()).isOne();
        assertThat(post("user/orders", Map.of(), token).path("size").asInt()).isEqualTo(5);
        var directory = post(service + "menus/save", Map.of("name","交易管理","side",2,"sort",0,"visible",1,"enabled",1),admin);
        var menu = new java.util.HashMap<String,Object>();
        menu.put("id",orderPage);
        menu.put("parentId",directory.get("id"));
        menu.put("name","成交查询");
        menu.put("side",2);
        menu.put("visible",1);
        menu.put("enabled",1);
        var saved = post(service + "menus/save",menu,admin);
        var access = post("auth/context",key,token).get("access");
        assertThat(access.path("groups").path("AdminOrder").asText()).isEqualTo("交易管理");
        assertThat(access.path("titles").path("AdminOrder").asText()).isEqualTo("成交查询");
        menu.put("version",saved.path("version"));
        menu.put("visible",0);
        saved = post(service + "menus/save",menu,admin);
        assertThat(post("auth/context",key,token).path("access").path("home").asText()).isEqualTo("/admin/empty");
        assertThat(post("admin/orders",Map.of(),token).has("items")).isTrue();
        menu.put("version",saved.path("version"));
        menu.put("enabled",0);
        saved = post(service + "menus/save",menu,admin);
        assertThat(post("admin/orders",Map.of(),token).asInt()).isEqualTo(403);
        assertThat(post("auth/context",key,token).path("access").path("home").asText()).isEqualTo("/admin/empty");
        menu.put("version",saved.path("version"));
        menu.put("enabled",1);
        menu.put("visible",1);
        post(service + "menus/save",menu,admin);
        var product = post("admin/products/create", Map.of("name","HTTP","imageUrl","/images/earbuds.svg",
                "price",80,"quantity",3,"saleStartAt","2023-12-31T16:00:00Z","online",1),admin);
        var start = OffsetDateTime.parse(product.path("saleStartAt").asText());
        assertThat(start.toInstant()).isEqualTo(Instant.parse("2023-12-31T16:00:00Z"));
        assertThat(start.getOffset()).isEqualTo(ZoneId.systemDefault().getRules().getOffset(start.toInstant()));
        assertThat(post("user/payments/status", Map.of("id", 2000000000000000000L), token).asInt()).isEqualTo(400);
        var hold = post("user/payments/reserve", Map.of("orderType",OrderKind.FLASH_SALE,"requestId","curl-payment",
                "targetId",product.path("id").asText(),"expectedPrice",80,"quantity",2),token);
        var payId = Map.of("id",hold.path("id").asText());
        assertThat(hold.path("expiresAt").asLong() - hold.path("serverTime").asLong()).isBetween(290000L, 300000L);
        var trend = post("admin/dashboard/charts",Map.of(),admin).path("lastSevenDays");
        assertThat(trend.size()).isEqualTo(7);
        assertThat(trend.get(6).get("soldQuantity").asLong()).isZero();
        var paid = post("user/payments/pay",payId,token);
        var today = post("admin/dashboard/charts",Map.of(),admin).path("lastSevenDays").get(6);
        assertThat(today.path("day").asText()).isEqualTo(LocalDate.now().toString());
        assertThat(today.get("soldQuantity").asLong()).isEqualTo(2);
        assertThat(today.get("spending").decimalValue()).isEqualByComparingTo("160.00");
        assertThat(paid.path("status").asInt()).isEqualTo(2);
        assertThat(paid.path("orderId")).isNotEqualTo(hold.path("id"));
        assertThat(post("user/payments/status",payId,token).path("orderId")).isEqualTo(paid.path("orderId"));
        assertThat(post("user/payments/status",payId,admin).asInt()).isEqualTo(400);
        var stock = post("user/warehouse",Map.of(),token).at("/items/0");
        assertThat(stock.path("quantity").asInt()).isEqualTo(2);
        var received = OffsetDateTime.parse(stock.path("createdAt").asText());
        assertThat(received.toLocalDate()).isEqualTo(LocalDate.now());
        assertThat(received.toInstant()).isBetween(Instant.ofEpochMilli(hold.path("serverTime").asLong()), Instant.now());
        assertThat(post("admin/orders",Map.of(),token).toString()).contains("139****0900").doesNotContain("13901010900");
        assertThat(post("admin/orders",Map.of(),admin).toString()).contains("13901010900");
        var latest = post(service + "users/roles",key,admin);
        post(service + "users/grant", Map.of("id",id.asText(),"version",latest.path("version").asText(),
                "reason","取消客服","ids",java.util.List.of(memberId)),admin);
        assertThat(post("auth/context",key,token).path("access").path("adminAccess").asInt()).isZero();
        assertThat(post("admin/orders",Map.of(),token).asInt()).isEqualTo(403);
        assertThat(post("admin/system/sessions/revoke", Map.of("userId", id.asText(), "reason","test"), admin).asInt()).isOne();
        assertThat(post("auth/context", Map.of(), token).asInt()).isIn(401, 403);
        var page = Map.of("page",1,"size",20);
        var loginLogs = post(service + "login-logs/page",page,admin);
        assertThat(loginLogs.toString()).contains("138****0000","HTTP_401").doesNotContain("13800000000",admin);
        var failures = post(service + "login-logs/page", Map.of("page",1,"size",20,"result",0),admin);
        assertThat(failures.path("items").size()).isPositive();
        failures.path("items").forEach(row -> assertThat(row.get("result").asInt()).isZero());
        assertThat(post(service + "login-logs/page",Map.of("page",1,"size",20,"start","2026-01-01T00:00:00Z",
                "end","2026-01-01T00:00:00Z"),admin).asInt()).isEqualTo(400);
        org.awaitility.Awaitility.await().atMost(java.time.Duration.ofSeconds(5)).until(
                () -> jdbc.queryForObject("select count(*) from sys_log_business where is_delete=0",Integer.class) >= 3);
        for (var type : java.util.List.of("api","business","error")) {
            var path = service + "logs/" + type;
            var records = post(path + "/page",page,admin).path("items");
            assertThat(records.isArray()).isTrue();
            if (type.equals("error")) continue;
            assertThat(records.size()).isPositive();
            var entry = post(path + "/detail",Map.of("id",records.get(0).get("id")),admin);
            assertThat(entry.path("id")).isEqualTo(records.get(0).get("id"));
            assertThat(entry.toString()).doesNotContain("SnapBuy@123",admin,token);
        }
        post("auth/logout", Map.of(), admin);
        assertThat(post("auth/context", Map.of(), admin).asInt()).isIn(401, 403);
    }
}

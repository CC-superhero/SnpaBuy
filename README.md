# SnapBuy

SnapBuy 是可独立运行的限时抢购系统，分为用户端和管理后台。

## 技术栈

- Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.12、Spring Security、MySQL、H2。
- Vue 3、Vite、Vue Router、Element Plus。用户界面按手机优先设计，管理后台适配桌面和手机。
- 日常启动使用 `application.yml` 的数据源。启用 `mysql` 时，`application-mysql.yml` 会覆盖主配置中的连接地址、驱动和账号。自动化测试单独使用 H2 内存库。

普通读写通过 MyBatis-Plus Mapper 完成，复杂查询和批量成交使用 `server/src/main/resources/mapper` 中的参数化 XML。启动时 `schema.sql` 仅创建缺失的表，已有表的结构变更需单独迁移。

旧库的 `sys_menu` 缺少别名和备注时，升级前执行一次 [upgrade-menu.sql](scripts/sql/upgrade-menu.sql)。新库无需执行。自定义按钮保存后需在角色管理授权，并由业务代码使用列表中的完整权限编号；别名不改变页面路由。

## 手动重建本地测试库

**仅在需要清空测试数据时执行。** 先停止后端并备份，确认选中的是可清空的测试库。脚本会删除并重建 23 张 SnapBuy 表，MySQL 的删表操作无法回滚。禁止用于生产库。

从项目根目录打开 MySQL 客户端，连接目标测试库后执行：

```sql
SELECT DATABASE();
```

核对库名后，在同一客户端执行：

```sql
SOURCE scripts/sql/rebuild.sql
```

也可以在数据库工具中选中测试库，按 UTF-8 整体执行 [rebuild.sql](scripts/sql/rebuild.sql)。脚本写入下方列出的本地管理员、内置角色、菜单、权限关联及三项业务配置，不插入演示商品。管理员密码以 BCrypt 摘要保存。普通启动不会执行重建脚本，也不会用 YML 覆盖已有管理员。若要按自定义配置初始化，请在新空库上使用正常启动流程。生产环境需先单独执行 `server/src/main/resources/schema.sql` 建表。

## 本地启动

在 `server/src/main/resources/application.yml` 直接填写端口、数据源、Redis、短信、管理员等配置。启动前确认 `spring.datasource.url` 指向本项目的数据库。选择 `mysql` 时，在 `application-mysql.yml` 中填写数据库地址、用户名和密码。

```powershell
[Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

上面的 PowerShell 命令仅用于新库生成 `snapbuy.data-key`。已有数据库必须沿用原来的密钥，否则无法解密历史资料。切换旧版本前请停止旧服务并备份数据库；已有明文资料会在首次启动时自动加密。手机号仍以明文保存，用于唯一登录。姓名、地址、银行卡、微信和支付宝收款码、头像地址及身份证号使用 AES-256-GCM 加密；业务接口读取时自动解密。

本地默认使用测试验证码，无需配置阿里云短信。请从固定目录启动，H2 文件、上传目录和日志路径均相对于工作目录。

```powershell
cd server
mvn spring-boot:run
```

再在另一个终端启动前端：

```powershell
cd web
npm ci
npm run dev
```

打开 Vite 输出的本地地址。前端将 `/api` 请求代理至 `http://localhost:8080`。

本地首次启动会创建一个管理员账号和三件演示商品：

- 管理员手机号：`13800000000`
- 管理员密码：`SnapBuy@123`
- 本地测试验证码：默认 `123456`，可修改 `snapbuy.sms.local-code`。注册页点击“获取验证码”会填入测试码，不发送短信。
- 管理员邀请码：`SNAPADMIN`

部署时在工作目录的 `config/application-prod.yml` 中填写 `snapbuy.admin.phone`、`snapbuy.admin.password`、`snapbuy.jwt-secret`、`snapbuy.data-key` 和短信配置。真实凭据只放在部署机，不提交到仓库。

## 业务时区

在 `server/src/main/resources/application.yml` 设置 `snapbuy.time-zone`（默认 `Asia/Shanghai`）。重启后端生效，前端通过响应头 `X-Time-Zone` 读取，无需重新构建。开抢、订单、仓库、日志筛选和每日统计均按此时区解释。数据库连接使用相同的会话时区；选用有夏令时的地区时，MySQL 需已加载相应时区表。

HTTP 日期时间带偏移，例如 `2026-12-29T09:00:00+08:00`。带偏移的输入按实际时刻换算，无偏移的输入按业务时间解释。纯日期、支付倒计时和登录到期毫秒值不变。闲置挂单的 `updatedAt` 请原样回传以保留微秒。诊断日志和到期判定仍使用 UTC。已有业务表保存的是无时区的本地时间，切换业务时区不会自动换算历史记录，存量库须先核对原时区。

## 注册短信

配置在 `server/src/main/resources/application.yml` 的 `snapbuy.sms` 下。默认的 `local` 模式不验证手机号归属。正式部署请设置 `snapbuy.sms.mode: aliyun` 并重启后端。此模式缺少必填配置时会阻止启动，需要提供：

| `snapbuy.sms.aliyun` 下的配置项 | 填写内容 |
| --- | --- |
| `access-key-id`、`access-key-secret` | 具有阿里云短信 SendSms 权限的访问凭据 |
| `sign-name` | 已审核的短信签名，不带方括号 |
| `template-code` | 已审核的验证码模板编号，如 `SMS_...` |
| `code-param` | 模板中唯一的验证码变量名，例如 `${code}` 填 `code`（默认） |

注册页通过 `POST /api/auth/verification-code` 提交 `{"phone":"手机号"}`。真实模式只返回重发等待秒数。验证码默认 6 位、5 分钟有效，同一手机号 60 秒内不可重发，单实例每分钟最多请求发送 60 次。新码发送成功后旧码失效，校验成功或连续输错 5 次后失效。验证码和限频记录只保存在单实例内存，服务重启后清空。发送失败不会回退到测试码。

## 需求规则

手机号唯一并用于登录，汉字昵称可重复；新用户必须使用未封禁用户的邀请码注册。平台抢购商品由管理员发布。默认每实付 1 元奖励 10 积分，邀请人每 100 元获得 1 积分；10 积分抵 1 元。优惠券长期有效，每单限一张，可与积分叠加，抵扣后实付金额须严格大于 1,000 元。

用户可从“我的仓库”按订单批次选取部分或全部库存上架到“闲置好物”，下架时未售出的数量返还原批次。上架时选择积分或优惠券，同一卖家的同一订单批次首次售出时发放一次奖励。抢购和闲置交易均使用模拟支付，不产生余额或提现。管理员转移库存时，双方会收到站内信。

## 接口请求

所有 `/api/` 业务接口使用固定路径和 POST。ID、筛选条件、分页和表单字段通过 JSON 或 multipart 请求体提交，不放在路径、查询串或自定义请求头中。登录凭证仍使用 `Authorization: Bearer …`。例如查询商品详情时向 `/api/products/detail` 提交 `{"id":1}`。静态页面和打包资源按浏览器默认方式加载。

## 商品图片

后台发布或编辑抢购商品时，直接点击“从设备选择图片”，页面会预览图片。支持 JPG、PNG、GIF、WebP、BMP 和 AVIF，单张上限 10 MB。图片保存在后端本地 `server/uploads/`，通过 `POST /api/images` 在请求体中传入 `filename` 读取；部署时可用 `snapbuy.upload-dir` 指向持久化目录，并与数据库一起备份。

## 验证

```powershell
cd server
mvn test
mvn package
```

```powershell
cd web
npm run build
```

后端 curl 流程示例位于 `scripts/curl-demo/smoke.ps1`。

历史测试报告保存在 `docs/QA-*/`，其中引用的 `evidence/` 原始截图、压测数据和归档仅在本地保存。

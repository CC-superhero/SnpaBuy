# SnapBuy

SnapBuy 是可独立运行的限时抢购系统，分为用户端和管理后台。

## 技术栈

- Java 17、Spring Boot 3.3.5、MyBatis-Plus 3.5.12、Spring Security、H2 本地开发数据库。
- Vue 3、Vite、Vue Router、Element Plus。用户界面按手机优先设计，管理后台适配桌面和手机。
- 使用 MySQL 时可启用 `mysql` profile；默认数据库保存在 `server/snapbuy.mv.db`。

普通读写通过 MyBatis-Plus Mapper 完成，复杂查询和批量成交使用 `server/src/main/resources/mapper` 中的参数化 XML。启动时 `schema.sql` 仅创建缺失的表，已有表的结构变更需单独迁移。

## 本地启动

首次启动前生成一个 32 字节的资料加密密钥，并安全保存。每次启动都必须提供同一个 `SNAPBUY_DATA_KEY`；丢失密钥后，已加密资料无法恢复。密钥不能提交到仓库或写入公开配置。PowerShell 生成方式：

```powershell
$env:SNAPBUY_DATA_KEY = [Convert]::ToBase64String([Security.Cryptography.RandomNumberGenerator]::GetBytes(32))
```

这个命令仅在当前终端设置密钥；正式使用时请从安全的密钥存储加载固定密钥。切换旧版本前请停止旧服务并备份数据库；已有明文资料会在首次启动时自动加密。手机号仍以明文保存，用于唯一登录。姓名、地址、银行卡、微信和支付宝收款码、头像地址及身份证号使用 AES-256-GCM 加密；业务接口读取时自动解密。

然后在设置了密钥的同一终端进入 `server` 目录启动后端：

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
- 注册验证码：`123456`
- 管理员邀请码：`SNAPADMIN`

部署时通过 `SNAPBUY_ADMIN_PHONE`、`SNAPBUY_ADMIN_PASSWORD`、`SNAPBUY_JWT_SECRET`、`SNAPBUY_DATA_KEY` 设置管理员、令牌密钥和资料加密密钥。请勿沿用本地演示凭据。

## 需求规则

手机号唯一并用于登录，汉字昵称可重复；新用户必须使用未封禁用户的邀请码注册。平台抢购商品由管理员发布。默认每实付 1 元奖励 10 积分，邀请人每 100 元获得 1 积分；10 积分抵 1 元。优惠券长期有效，每单限一张，可与积分叠加，抵扣后实付金额须严格大于 1,000 元。

用户可从“我的仓库”按订单批次选取部分或全部库存上架到“闲置好物”，下架时未售出的数量返还原批次。上架时选择积分或优惠券，同一卖家的同一订单批次首次售出时发放一次奖励。抢购和闲置交易均使用模拟支付，不产生余额或提现。管理员转移库存时，双方会收到站内信。

## 接口请求

所有 `/api/` 业务接口使用固定路径和 POST。ID、筛选条件、分页和表单字段通过 JSON 或 multipart 请求体提交，不放在路径、查询串或自定义请求头中。登录凭证仍使用 `Authorization: Bearer …`。例如查询商品详情时向 `/api/products/detail` 提交 `{"id":1}`。静态页面和打包资源按浏览器默认方式加载。

## 商品图片

后台发布或编辑抢购商品时，直接点击“从设备选择图片”，页面会预览图片。支持 JPG、PNG、GIF、WebP、BMP 和 AVIF，单张上限 10 MB。图片保存在后端本地 `server/uploads/`，通过 `POST /api/images` 在请求体中传入 `filename` 读取；部署时可用 `SNAPBUY_UPLOAD_DIR` 指向持久化目录，并与数据库一起备份。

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

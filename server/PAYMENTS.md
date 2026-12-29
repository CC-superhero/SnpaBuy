# 库存预占与模拟支付接口

前端下单流程：确认数量和抵扣 → reserve 成功并得到 PENDING → 展示倒计时和应付金额 → pay 或 cancel。刷新页面时用 pending 恢复。所有请求使用 POST、登录凭证及 JSON 请求体，响应按原接口规范读取 data。

| 路径 | 请求体 | 返回 |
| --- | --- | --- |
| /api/user/payments/reserve | 下方两个示例之一 | 一笔支付记录 |
| /api/user/payments/pending | {} | 当前买家待支付记录数组，按到期时间升序 |
| /api/user/payments/pay | {"id":"支付记录编号"} | 模拟支付后的实际状态 |
| /api/user/payments/cancel | {"id":"支付记录编号"} | 取消后的实际状态 |

平台抢购：targetId 是平台商品 ID，expectedPrice 是商品单价。积分和优惠券可省略。

```json
{
  "requestId": "a7bf0140-cb37-46d8-bc53-519cca185c60",
  "orderType": "FLASH_SALE",
  "targetId": 12,
  "quantity": 1,
  "expectedPrice": 1500,
  "pointsToUse": 10,
  "couponId": 5
}
```

闲置交易：targetId 是挂单库存 ID。expectedUpdatedAt 原样传入 /api/market/detail 返回的 updatedAt，不要截断小数秒；expectedPrice 取 listingPrice。闲置不使用积分或券。

```json
{
  "requestId": "471f71d2-9691-40b6-ae18-575f84b1371a",
  "orderType": "MARKETPLACE",
  "targetId": 23,
  "quantity": 2,
  "expectedPrice": 100,
  "expectedUpdatedAt": "2026-12-28T12:00:00.123456"
}
```

## 对接细节

- 每次新下单生成唯一 requestId（最长 64 字符）。请求超时重试沿用同一编号和购买参数。每个买家对同一商品或挂单只允许一笔待支付单。已取消、超时后重新购买须换新编号。
- 返回 id 是字符串，成交后也是订单号，勿转为 JavaScript Number。商品字段为 orderType、targetId、productName、imageUrl、sellerName、quantity；闲置须展示付款对象 sellerName。
- amount、pointsDiscount、couponDiscount、payable 均为元，pointsBalance 为可用积分。以服务端报价为准。下单即预扣库存、积分及券，取消或过期返还。只有成交才入库、记入消费统计和发奖励。
- expiresAt 和 serverTime 是毫秒时间戳，倒计时初值为两者之差。每笔保留 5 分钟。后台每秒扫描一批到期记录，支付时再次校验时间。倒计时结束可调用 cancel 取得最终结果。
- 必须检查 status：PENDING 待支付、PAID 已成交、CANCELLED 已取消、EXPIRED 已过期。重复支付或取消返回已落库的状态，即便 HTTP 成功也只有 PAID 表示成交。查询已成交订单仍用 /api/user/orders。
- 旧 /api/user/products/purchase、/api/market/buy 仍为一步模拟成交，只能使用未预占库存。新页面不要把旧接口作为第二步。当前没有微信、支付宝真实收款及回调。

## 后端运行

application.yml 默认关闭 Redis，数据库事务独立保证库存。提供 Redis 后设置 SNAPBUY_REDIS_ENABLED=true、SNAPBUY_REDIS_HOST、SNAPBUY_REDIS_PORT（默认 6379），按需设置 SNAPBUY_REDIS_USERNAME、SNAPBUY_REDIS_PASSWORD、SNAPBUY_REDIS_DATABASE（默认 0）、SNAPBUY_REDIS_PREFIX（默认 snapbuy，不同环境分开）。Redis 使用 Lua 原子预扣可售数量，快照 30 秒过期；连接错误后 5 秒内走数据库。数据库 payment_reservations 表由 schema.sql 初始化，时间字段按 UTC 保存，Redis 键失效不改变支付状态。

验收脚本 scripts/curl-demo/payments.ps1 仅用于隔离测试库，要求 PowerShell 7、本地验证码模式、默认管理员手机号和邀请码，测试管理员密码由环境变量 SNAPBUY_TEST_ADMIN_PASSWORD 提供。传入 -BaseUrl http://127.0.0.1:8080/api 会创建两名测试用户与测试交易。

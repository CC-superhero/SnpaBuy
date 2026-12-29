# SnapBuy 数据库重构设计：交易、商品与仓库

**评审稿，未修改项目库。** 隔离 MySQL 8 的[查询对比结果](SnapBuy表结构性能评审.md)表明原拆表会拖慢大户列表；本稿已按评审调整。 按[后端方案](SnapBuy后端重构方案.md)第 3.2–3.5 节从空库初始化。已确认三项：商品按交易时的不可变版本显示；每次入库和转入独立建批次；一步购买与预占共用交易明细，订单号、支付号独立。以下字段名、索引和约束是实施建议。两端订单改为[服务端分页](SnapBuy前端配套改造方案.md)，测试见[回归清单](SnapBuy接口权限与回归清单.md)。

## 1. 核心关系

**商品信息存一份，交易条件存一份，批次决定入库归属。** 例如耳机原价 100 元，A 以 80 元转售给 B。B 的仓库关联自己的成交明细，入库单价为 80 元；商品名称和图片来自该次交易锁定的版本。A 剩余的耳机仍按 A 的原批次计算。改商品名、清空 A 的可售量都不改变 B 的订单。

```mermaid
erDiagram
    PRODUCTS ||--|{ PRODUCT_VERSIONS : "发布版本"
    PRODUCT_VERSIONS ||--o{ TRADE_DETAILS : "锁定商品"
    USER_ACCOUNTS ||--o{ TRADE_DETAILS : "购买"
    USER_ACCOUNTS ||--o| BUYER_SPENDING : "按成交同步累计"
    TRADE_DETAILS ||--o| PAYMENT_RESERVATIONS : "预占时创建"
    TRADE_DETAILS ||--o| INVENTORY_ORDERS : "成功才成交"
    PAYMENT_RESERVATIONS o|--o| INVENTORY_ORDERS : "唯一支付关联"
    INVENTORY_ORDERS ||--|{ INVENTORY_BATCHES : "首次入库和后续转入"
    USER_ACCOUNTS ||--o{ INVENTORY_BATCHES : "持有"
    INVENTORY_BATCHES ||--|{ INVENTORY_ITEMS : "可用行和挂单行"
```

对照[现有 11 张表](../server/src/main/resources/schema.sql)，保留 10 个原表名，`purchase_receipts` 改为 `trade_details`，新增 `product_versions`、`inventory_batches` 和 `buyer_spending`。共 **14 张业务表 + 6 张权限与会话表 + 3 张诊断日志表 = 23 张表**。不另建一张旧回执副本。除配置自然键外，系统生成的记录 ID、批次 ID 及关联列均为 `VARCHAR(19)` 雪花字符串；状态、类型为整数。金额（元）与积分均用两位小数的定点数，时间精确到微秒。下表省略普通行主键 id。

### 1.1 全部 23 张表的公共字段（已确认，待实施）

第 2、5 节的 14 张业务表和第 5 节末列出的 9 张权限、会话及日志表，每张表都包含以下五列。配置、关联和汇总表也不例外。后文只列业务字段；同名时间列复用，不重复建列。

| 字段 | MySQL 8 定义 | 写入规则 |
|---|---|---|
| `is_delete` | `TINYINT NOT NULL DEFAULT 0` | 仅允许 0 未删除、1 已删除；逻辑删除同时更新修改人和修改时间。 |
| `created_by` | `VARCHAR(19) NULL` | 创建人的用户雪花 ID，插入后不变。 |
| `created_at` | `DATETIME(6) NOT NULL` | 创建时间，插入后不变。 |
| `updated_by` | `VARCHAR(19) NULL` | 最后一次实际修改的用户雪花 ID，初始等于创建人。 |
| `updated_at` | `DATETIME(6) NOT NULL` | 初始等于创建时间；每次实际变更由服务端更新，精确到微秒。 |

- **写入来源**：按[后端方案第 3.5、3.6 节](SnapBuy后端重构方案.md)自动填充。登录请求的创建人和修改人取 `SecureUtil.getUserId()` 返回的用户 ID，代用户操作记管理员，不记资产接收人。自主注册用本次分配的账号 ID，登录成功签发会话时用已核验的账号 ID；初始化、匿名失败日志、自动到期等无用户操作的场景用 NULL，不伪造 0 或管理员。异步任务保留原事件的操作者及时间；不同买家的批量成交逐行传值，跨用户合计的系统更新不冒用其中一人。重试无实际变更不刷新时间。保留原有业务时区和日志 UTC 约定，同一表内统一时间口径。
- **所有查询**：每张表、每次引用均限定 `is_delete=0`，包括按 ID 查询、联表、自关联、子查询、EXISTS、分页及 COUNT、登录授权、报表对账、日志、定时扫描、FOR UPDATE、原单回查、防重与库存归还。主表条件与括号内的业务条件用 AND 连接；LEFT JOIN 右表的未删除条件放在 ON，避免丢失无关联记录的主行。先过滤再排序、分页或取前十。
- **变更范围**：更新和逻辑删除均限定 `is_delete=0`，删除按主键更新标志、修改人和时间，保留创建信息；同一行重复删除不再改时间。商品不另设删除时间列。有字段不代表允许删除。
- **业务状态独立**：账号注销用 status=3，库存移除用 REMOVED，挂单下架、支付取消或超时、会话撤销、角色停用均走原状态，以上操作不置 is_delete=1。订单、支付、流水、被引用版本、入库批次、汇总及审计不开放通用删除。三类诊断日志到期仍按已确认的保留期分批清理。
- **唯一与关联**：订单、支付、请求号和首奖的唯一约束不加删除标志。角色、菜单 code 保持唯一；授权关系撤销时标记删除，再次授予时用专用 UPDATE 按原联合唯一键和 `is_delete=1` 恢复原行并写修改信息，不先查询已删关系，保留每次授权审计。读取权限与统计有效绑定只认未删除关系和有效父记录；初始化不能恢复被撤销的授权。
- **排序**：一般列表按 `created_at DESC, id DESC`，需要最近修改顺序时按 `updated_at DESC, id DESC`；无 id 的配置表、买家汇总表分别用 config_key、buyer_id 作同时间的排序键。保留仓库入库时间、闲置上架时间、订单成交时间、消息未读优先、排行及菜单自定义顺序。仓库响应的 createdAt 仍映射 received_at。只给实测需要的查询建组合索引，不给全部表机械增加单列索引。

## 2. 七张交易相关表

| 目标表 | 主要存储字段 | 删除或移出的字段及查询方式 |
|---|---|---|
| `products` | current_version_id、total_quantity、remaining_quantity、sale_start_at、online | name、image_url、description、price 移到版本。总投放量和实时可售数含义不同，保留两者，抢购不现场汇总流水。 |
| `product_versions`（新增） | product_id、name、image_url、description、price、created_at | 一次内容变更新建一行，库存扣减、上下架不创建版本。price 为该版平台标价，不能替代闲置成交价。 |
| `trade_details`（替代 purchase_receipts） | buyer_id、request_id、order_type、target_id、expected_updated_at（闲置请求版本）、product_version_id、quantity、unit_price、points_used、coupon_id、coupon_discount、active_slot、created_at | 统一保存购买意图和约定条件，去掉回执的 inventory_id、paid_amount、product_id。原商品 ID 从版本取得，原库存行按第 3 节查。无需另存商品名称、图片、卖家昵称或订单号。 |
| `payment_reservations` | trade_id、status、expires_at、finished_at | 买家、请求号、目标、数量、券和抵扣从交易明细取。移除重复商品字段、seller_id、seller_name、amount、payable、points_held 和 active_slot。预占创建时间使用本表 created_at，与同事务明细创建时间一致。 |
| `inventory_orders` | trade_id、buyer_id、payment_id（可空）、quantity、simulated_paid、created_at、first_reward_order_id（可空） | 保留 buyer_id 支持买家直接分页。保留 quantity 和实付，供成交趋势单表统计。移除 order_type、seller_id、inventory_id、product_id、product_name、image_url、amount、points_discount、coupon_discount。 |
| `inventory_batches`（新增） | order_id、owner_id、source_type、received_at | 批次是订单、持有人、来源和入库时间的依据。首次入库来源 1 平台抢购或 2 购买闲置；每次转入含转回为 3 转移库存。转入保留取得订单，不改原批次持有人。 |
| `inventory_items` | batch_id、owner_id、received_at、quantity、status、online、listing_price、listing_reward_type、listed_at、updated_at | 保留 owner_id、received_at 支持按持有人和入库时间分页。移出 order_id、source_type；去掉 product_id、product_name、image_url、purchase_price、listing_reward_granted。挂单时间与入库时间独立。 |

**查询字段的约束**：明细 `UNIQUE(id,buyer_id,quantity)`，订单 `(trade_id,buyer_id,quantity)` 复合外键引用它；批次 `UNIQUE(id,owner_id,received_at)`，库存 `(batch_id,owner_id,received_at)` 复合外键引用它。上述字段均非空，时间同为微秒精度。查询键由后端在同一事务从父记录复制，不接收前端赋值，不允许独立修改。拆单沿用原批次，转入另建批次；下架、释放仍只按 batch_id 找原行。订单的 trade_id 唯一性不能被复合外键替代。

**版本约束**：新建商品在同一事务中先以空指针插入商品、再插入版本、最后绑定当前版本。版本表设 UNIQUE(product_id,id)，商品 (id,current_version_id) 复合外键引用该键，建表后补循环外键；绑定失败整笔回滚；提交前必须有且仅有一个属于本商品的当前版本。只有待开抢时允许编辑内容；换图用新文件标识，不覆盖原图。历史版本和仍被引用的原图不能随商品下架、删除或缓存清理丢失。保留已有删除前置校验，有引用的版本禁止级联删除。支付和历史单不经过“当前在线商品”筛选。

**删除商品（已确认）**：与平台预占、一步成交共用商品行锁。锁内按该商品的全部版本查库存记录（含数量为零或已移除的原行）；按类型 1 和商品 ID 查有效占位（到期未释放仍算）。命中任一条件都拒绝。否则在同一事务设置 is_delete=1、online=0，更新修改人和修改时间并记审计，保留商品和版本。管理列表、公开列表、下次开抢、详情和商品统计均排除 is_delete=1 的商品，不能再编辑、上架或新购；按原请求号重查和历史支付查单只关联未删除的交易明细、不可变商品版本及相应支付或订单记录，不依赖已删除的商品主行。提交后失效库存快照，重复删除不重复记成功。

**价格和数量**：平台锁定当时标价，闲置锁定当次挂单价。金额 = unit_price × quantity，积分抵扣 = points_used ÷ 10，预占应付 = 金额 − 积分抵扣 − coupon_discount。按既定 0.1 积分步长精确到分，券记录实际抵扣值。确认时验证实付与锁定应付一致。订单保留成交事实 simulated_paid；仓库 purchasePrice 取单件成交原价 unit_price，不拿实付除以件数。明细数量是本次购买件数，库存数量是目前剩余件数，二者不能互相覆盖。


## 3. 成交、回执和预占共用一条明细

| 入口或状态 | 明细 | 支付 | 订单与入库 |
|---|---|---|---|
| 平台一步抢购、闲置一步购买 | 每笔成功交易一行 | 无 | 各有一笔订单，payment_id 为空；生成初始批次和在库行 |
| 预占成功 | 新建，active_slot = 1 | 待支付，5 分钟有效 | 无 |
| 确认支付 | 复用原行，清空 active_slot | 改为已支付 | 新建一笔订单，关联该支付；入库一次 |
| 取消、到期释放 | 保留原行，清空 active_slot | 已取消或已超时 | 无；退回锁定数量及适用的积分和券一次 |
| 请求失败、事务回滚 | 不留下半笔新明细 | 不推进状态 | 无部分入库、资产或成功通知 |

- **目标与商品**：order_type = 1 时 target_id 为平台商品 ID，必须等于锁定版本的 product_id；2 时为卖家挂单行 ID，版本从该行的批次 → 取得订单 → 交易明细继承。前者标识哪个商品只能预占一次，后者标识具体哪次挂单，不能只按版本号防重。两类目标分别校验，不把一个多态列同时外键到两张表。卖家由原挂单的批次持有人确定，不查询同名用户或当前持有人。
- **请求防重**：`trade_details UNIQUE(buyer_id,request_id)`，不加入口维度。平台一步与两种预占均要求非空请求号。先按本人和请求号查明细，对比类型、目标、数量、报价、积分和券。相同入口同参按原结果返回，异参拒绝；跨入口不可另建交易或把一步成交伪装成预占。旧平台一步回执只可返回该入口的原成交；待付引导查单，已取消或超时需用户重新发起新请求。旧闲置一步接口没有请求号，单独允许 NULL；仍按挂单更新时间核对版本，锁内取该版售价并校验余量，禁止自动重试，不承诺该接口按请求号去重。
- **挂单版本（已确认）**：闲置预占和旧闲置一步在锁内校验 expectedUpdatedAt 等于挂单变动前的 updated_at，以微秒精度将请求值写入明细 expected_updated_at；平台明细此列为 NULL。它是买家看到的报价版本，不是上架时间、商品内容版本或扣减后的时间。每次影响报价或可售量的变更都推进挂单版本，同一微秒内连续更新也必须可区分。预占重试用原明细比对该值，不读取最新挂单代替；已下架、售罄或已删除商品不妨碍重取原结果。
- **有效预占**：`UNIQUE(buyer_id,order_type,target_id,active_slot)` 移到交易明细，只有待支付占 1，其他均为 NULL。一步入口也在目标及账号锁内检查待付，不能绕过已有预占。明细的交易条件锁定后不改，只有占位随终态在同一事务释放；判断状态以支付表为准。Redis 只缓存可售数。延迟清理、重复任务及支付竞争沿用后端方案第 7.1 节的锁顺序和状态复核。
- **支付与成交绑定**：支付、订单各自的 `trade_id` 都是非空唯一外键。支付增加 `UNIQUE(id,trade_id)`，订单除 `payment_id VARCHAR(19) NULL UNIQUE` 外再用 `FOREIGN KEY (payment_id,trade_id) REFERENCES payment_reservations(id,trade_id)`，防止把甲的支付挂到乙的明细。一步成交允许 NULL，但服务须确认该明细没有支付；预占成交必须匹配已支付记录。同一事务处理状态、库存、权益、订单、批次和通知。对账检查孤立明细、已付无单、未付有单及空支付号错配，发现异常禁止再次扣款。
- **回执查询**：由请求键 → 明细 → 订单 → 唯一初始批次（来源 1 或 2）→ 该批次原在库行取得 inventoryId。原价、抵扣、实付和数量由明细和订单返回，余额沿用当前余额。即使全量转移、转售或移除，也不能按现有库存反推原成交。批量抢购先批查旧结果；本批相同请求按键合并，同键异参拒绝。预分配各行 ID 后批量写，按请求键关联结果，不用自增回填或行号推算。唯一键竞争失败回滚后重读，不能把未提交结果当作成功。

## 4. 批次、挂单和首售

1. **首次入库**：订单有且只有一个初始批次，持有人是买家。建议用生成列 `CASE WHEN source_type IN (1,2) THEN order_id END` 加唯一索引，转入批次不占该键。每批恰有一条原在库行，用 `CASE WHEN listed_at IS NULL THEN batch_id END` 加唯一索引。每单必须有初始批次、每批必须有原行，这两项由成交事务保证并对账；生成列仅用于约束，不由业务写入。H2 和 MySQL 8 分别验证生成列和多个 NULL 的行为。
2. **上架与归还**：在库行的 listed_at 永远为空；全量、部分上架都扣原行并新建挂单，挂单的 batch_id、listed_at、售价、奖励选择不再改写。可售数归零的原行仍保留，列表隐藏。挂单下架只把未锁定余量加回同批原行；仍有待付则保留已下线挂单，最后一笔终态后关闭。取消或超时，仍在售则返挂单，否则返原行。挂单结清后为已移除，保留时间和关联供历史查询。管理员强制上架也单独建挂单，默认售价取取得订单的单价，不能直接改写原行。
3. **调零与移除**：有待支付的挂单禁止调整数量或移除。移除或调零原在库行时，记审计，数量置零、状态改为 REMOVED，保留批次和空 listed_at。仅同批有效挂单的下架或释放可以锁定该原行，按本次应归还量恢复 OWNED；重复归还不得再次加数。例：8 件上架 4 件，管理员清掉在库 4 件，挂单卖出 1 件再下架，最终在库 3 件。
4. **转移与转售**：仅允许转移未上架的可用量。每次转入均新建批次和在库行，沿用原订单；整批转出也不改原持有人。闲置成交则给买家新建订单、批次和在库行。卖家挂单不能改成买家的库存。例：A 批 8 件、B 批 2 件同名耳机，A 上架 4、售出 1、下架剩余 3，最终 A 为 7、B 为 2，买家另得 1。
5. **首奖**：卖出挂单 → 批次 → 卖家取得订单。该订单的 `first_reward_order_id` 是可空唯一自关联，指向首次符合条件的闲置成交订单。先写成交，再按取得订单 ID 且该列为空条件更新；仅更新成功者发奖。通过该成交的挂单查实际获奖人和类型，金额以积分流水或券为准。未选类型或金额舍入为零不占资格。转移共享资格，转售给买家后新订单有独立资格。发放、通知和标记同事务回滚。

## 5. 其余七张业务表

| 表 | 保留的业务事实 | 去重和约束 |
|---|---|---|
| `user_accounts` | 手机号、密码摘要、昵称、邀请码、inviter_id、status、points、个人资料、创建时间 | 手机号和邀请码分别唯一；邀请人昵称关联同表。角色只存 sys_user_role，旧 role 按内置角色派生。一个状态列替换 banned、deleted，旧标志由其投影。可用积分是锁定扣减的余额，流水负责对账。沿用敏感资料加密。注销沿用原占位处理，手机号列至少容纳 `DELETED-` 加 19 位 ID，邀请码列至少容纳 `GONE` 加 19 位 ID；不向页面返回占位值。原手机号重新注册后以新账号 ID 区分，历史关系、资产和通知不跟随手机号。 |
| `business_config` | config_key、config_value | 保留配置键；配置影响新业务，不覆盖旧交易条件、已发奖励及实付。 |
| `buyer_spending`（新增） | buyer_id 主键兼外键、total_paid DECIMAL(24,2) NOT NULL | 买家 ID 沿用账号雪花号，一人一行；索引 `(total_paid DESC,buyer_id ASC)`。只统计已成交实付，按订单可重建，启用门槛见第 7 节。 |
| `coupons` | owner_id、amount、used、source、created_at | 保留面额及可用性；预占占用，取消或到期释放，确认不重复核销。实际抵扣额在明细；同券释放后可再用，不对历史明细的 coupon_id 单列做唯一限制。 |
| `points_ledger` | owner_id、change_amount、change_type、memo、created_at | 记录实际增减，建议加可空 trade_id 追溯交易，管理员手工发放不强绑订单。不能用当前比例推算历史积分。 |
| `notices` | owner_id、title、content、read_flag、created_at | 内容是发信当时的文字，不能按最新昵称或商品名重新拼接。按收件人、未读优先、时间与 ID 排序。 |
| `admin_operations` | operator_id、operator_name、target_type、target_id、action、detail、created_at | 操作者昵称为当时的审计快照，保留；目标类型和 ID 定位对象，详情不重复拼接内部 ID 或敏感资料。 |

另 9 张表按后端方案第 4、9 节：`sys_role`、`sys_user_role`、`sys_menu`、`sys_role_menu`、`auth_session`、`auth_login_log`、`sys_log_api`、`sys_log_business`、`sys_log_error`。用户与角色、角色与菜单只存关联，不再保存用户菜单副本。

## 6. 关联查询与性能验收

仓库主查询示意（Mapper XML 静态片段，示例仅列部分字段，未执行）：

```sql
SELECT i.id, b.owner_id, v.product_id, v.name AS product_name, v.image_url,
       t.unit_price AS purchase_price, t.order_type, b.source_type,
       b.received_at AS created_at, i.listed_at, i.quantity, i.status
FROM inventory_items i
JOIN inventory_batches b ON b.id = i.batch_id
JOIN inventory_orders o ON o.id = b.order_id
JOIN trade_details t ON t.id = o.trade_id
JOIN product_versions v ON v.id = t.product_version_id
WHERE i.owner_id = #{currentUserId} AND i.is_delete = 0
  AND b.is_delete = 0 AND o.is_delete = 0 AND t.is_delete = 0 AND v.is_delete = 0
  AND i.status IN (1, 2) AND (i.status = 2 OR i.quantity > 0)
ORDER BY i.received_at DESC, i.id DESC
LIMIT #{size} OFFSET #{offset}
```

- **仓库与闲置**：本人 ID 从登录上下文获取。仓库按 i.received_at、v.name、i.status 筛选；闲置按 i.listed_at、i.listing_price、可见状态和可售数量筛选。公开市场卖家为当前挂单批次持有人。仓库的购买卖家从取得订单的交易目标关联原挂单，不取当前持有人。平台显示平台；转入仓库按转移来源展示，不把原交易双方联系方式透给接收方。昵称、手机号按账号 ID 查询，注销按原规则隐藏或脱敏。
- **订单与支付**：从订单或支付关联明细和商品版本；本人订单限定 o.buyer_id，支付查单限定 t.buyer_id。仅闲置按类型左连接卖出挂单和批次，避免筛掉平台订单。后台卖家昵称过滤在数据库执行，不把重名用户合并。分页与总数使用相同条件，业务时间相同时用行 ID 排序。页面不逐条请求商品、账号或批次。
- **运营概览**：七日趋势直接按订单成交时间汇总 simulated_paid 和 quantity，全期总额与排行读取 buyer_spending。禁止再直接连接一对多的批次、库存或角色后求和，也不能用 SUM(DISTINCT 金额) 去重。用户按账号状态计数；库存条数排除已移除行和零件数原在库行，下架待结算单独可见。件数另对账。
- **索引**：订单 `(buyer_id,is_delete,created_at,id)`、`(is_delete,created_at,id)`，以及趋势覆盖索引 `idx_order_trend(is_delete,created_at,simulated_paid,quantity)`；库存 `(owner_id,received_at,id,status,quantity)`、`(batch_id,status)`、`(status,online,listed_at,id)`；批次 `(order_id,source_type)`；明细 `(buyer_id,active_slot,id)`、`(product_version_id)`、`(order_type,target_id,active_slot)`；支付 `(status,expires_at,id)`；版本 `(product_id,created_at)`。保留唯一键及外键所需索引，合并相同前缀需验证执行计划。订单 `(buyer_id,simulated_paid)` 仅用于索引对照与对账评估；汇总启用后再测是否值得保留。禁止级联删除交易链。
- **验证**：在 MySQL 8 隔离库用 EXPLAIN 检查查询及分页计数计划，特别核对模糊搜索、待付列表和到期扫描；记录每页 SQL 次数，禁止随行数逐条增加。读查询按需关联，成交路径按既定顺序只锁必要记录，不对整张关联结果加锁。按回归清单重跑足量和限量压测后再定索引。

## 7. 实时概览：每次打开、刷新都读已提交数据

**验收目标**：同机 MySQL 8 常规负载，常用分页与详情 P95 ≤ 200 毫秒，卡片 ≤ 300 毫秒，图表 ≤ 500 毫秒，且各项不得慢于现版同场景。抢购峰值另按[回归清单](SnapBuy接口权限与回归清单.md)第 4 节验收。已有[隔离 SQL 测量](SnapBuy表结构性能评审.md)，仍须完成接口和混合写入验收。

[当前概览服务](../server/src/main/java/com/snapbuy/service/impl/DashboardServiceImpl.java) 的卡片用两次 selectList(null) 把全部用户和商品实体读入 JVM，即使只要人数和余额，也会读取资料大字段。[图表 SQL](../server/src/main/resources/mapper/InventoryOrderRepository.xml) 已有七天范围过滤，但消费榜先关联用户再按昵称、电话等字段分组。不能把这些代码层面的开销当成已经测得的耗时占比。

**一致性边界**：两个 POST 各自请求主库，使用独立、短时的只读一致性快照（MySQL 8 同一连接、可重复读、普通非锁定查询）。在权限通过后建立本次统计快照，捕获一次业务时间作为开抢及日期边界。所有快照建立前已提交的变更都应可见；请求期间提交的变更最迟下次刷新可见。禁止跨请求复用统计结果、异步延迟汇总或从可能滞后的副本读取。两个请求可以跨越一次提交，不能声称天然同一时点；无并发写时分类与总量必须相等。页面刷新重新发请求，不沿用旧结果。

| 接口 | 业务查询预算（鉴权另计，接口耗时包含鉴权） | 读取与约束 |
|---|---|---|
| 10 卡片 | 最多 4 条，均返回一行 | 账号分类与当前积分余额合查；商品总数与在抢数合查；可见库存行数；全期订单实付总额。无需版本、批次、用户角色联表。 |
| 11 图表 | 最多 3 条，最多 7 + 10 + 1 行 | 近七天实付和销量一次聚合；消费汇总关联未删除账号，按全期实付降序、买家 ID 升序取前十；三类人数共用卡片的分类定义，只做一次聚合。 |
| 20 最近操作 | 独立请求，仅有 audit:read 时发出 | 保持原操作记录接口的范围与排序，前台只展示最近 5 条。失败或变慢不影响两组数字。 |

以下为**目标结构**上的参数化查询示意。时间参数由服务端按业务时区传入，落地 Mapper XML 时转义小于号。金额用 DECIMAL，不用浮点；空集补零。卡片积分延续现有 pointsIssued 的实际含义（全体账号当前积分余额合计），不能替换成历史累计发放额。

```sql
SELECT COUNT(*) AS users,
       COUNT(CASE WHEN status = 1 THEN 1 END) AS active_users,
       COUNT(CASE WHEN status = 2 THEN 1 END) AS banned_users,
       COUNT(CASE WHEN status = 3 THEN 1 END) AS deleted_users,
       COALESCE(SUM(points), 0) AS points_issued
FROM user_accounts WHERE is_delete = 0;

SELECT COUNT(*) AS products,
       COUNT(CASE WHEN online = 1 AND remaining_quantity > 0
                       AND sale_start_at <= #{asOf} THEN 1 END) AS on_sale_products
FROM products WHERE is_delete = 0;

SELECT COUNT(*) AS inventory_items
FROM inventory_items
WHERE is_delete = 0 AND ((status = 1 AND quantity > 0) OR status = 2);

SELECT COALESCE(SUM(total_paid), 0) AS consumption_total
FROM buyer_spending WHERE is_delete = 0;
```

图表的分类计数复用第一条的计数部分，省去余额。日统计按**成交时间**取今天及前 6 天，左闭右开，应用按日补齐缺失日期。排行榜不套七天过滤。保留注销用户成交，重名按 ID 区分，同额按字符串 ID 升序。未授权不选取手机号，注销账户的昵称按原展示规则处理，不回传占位电话。

```sql
SELECT DATE(o.created_at) AS sale_day,
       SUM(o.simulated_paid) AS spending, SUM(o.quantity) AS sold_quantity
FROM inventory_orders o
WHERE o.is_delete = 0
  AND o.created_at >= #{from} AND o.created_at < #{until}
GROUP BY DATE(o.created_at)
ORDER BY sale_day;

SELECT r.buyer_id AS user_id, u.nickname, r.total_paid
FROM buyer_spending r
JOIN user_accounts u ON u.id = r.buyer_id AND u.is_delete = 0
WHERE r.is_delete = 0
ORDER BY r.total_paid DESC, r.buyer_id ASC
LIMIT 10;
```

**汇总随成交提交，订单是对账依据。** 空库从零开始。平台、闲置的一步成交和预占确认共用一处写入：只有新订单成功插入后，按该订单 buyer_id 将 simulated_paid 原子加到 buyer_spending。首笔即使实付为零也建行；没有订单的用户不进榜。不同交易同一买家累加，不用先读再覆盖。一个批次只汇总新插入的订单，按买家归并、固定顺序更新，遵守既有锁序。重复请求或唯一键冲突回滚并查原单，不能重复加款。预占、取消、过期、上架、转移不累计；注销保留历史。汇总失败则整笔成交回滚。

**对账与启用**：按同一快照从订单 GROUP BY buyer_id 重算，与汇总双向比对缺行、多行、金额、前十与总额。发现差异停用汇总读、回到订单精确统计，查清原因后在停止成交写入的维护窗口重建并复核。禁止带差异切流。上线前对比开关汇总写的锁等待、成交吞吐、P95、幂等与回滚；通过[回归清单](SnapBuy接口权限与回归清单.md)第 4 节全部性能门槛后才启用。七日消费和销量始终直接查有效订单，不依赖买家汇总开关。预占和取消没有成交订单，不进入趋势。

## 8. 业务查询：控制联表范围和写入代价

| 查询 | 实施要求 | 重点验证 |
|---|---|---|
| 用户、下级、转移候选 | 从账号及 inviter_id 限定范围，用 EXISTS 判断授权关系或批量查当前页角色。昵称、手机保持原筛选语义。 | 重名、多角色不重复；验证 (inviter_id,created_at,id)；不为拿昵称读取整份加密资料。 |
| 个人与管理订单 | [当前后台](../server/src/main/java/com/snapbuy/service/impl/OrderServiceImpl.java) 先加载全部订单和账号再过滤。将四项筛选移至 SQL，个人先限 buyer_id，卖家筛选只按原挂单关系。 | 原订单号包含匹配不能改成仅精确匹配。先过滤后分页，展示字段仅批量取中选记录；核对同秒排序、深页、零结果。 |
| 仓库、后台库存、闲置 | 先限批次归属、时间或可售状态。只用于展示的关联可在分页后按 ID 批取；商品名参与筛选时必须在分页前关联版本。 | count 与列表使用相同可见性及筛选条件，计数不带无关排序或图片字段。验证同批多挂单、待结算和转入记录。 |
| 商品与大厅轮询 | 排除已删除，再按 online、sale_start_at 和当前版本取字段，保持每页 6 条、全部在抢与下次开抢。对比 (is_delete,online,sale_start_at,id)。 | 分别量分页、总数、在抢全集、下次开抢和响应体。抢购库存始终取实时值，不能以截断在抢列表或延长轮询换速度。 |
| 待付、查单、释放 | 查单走支付主键或 (buyer_id,request_id)；本人待付对比从买家明细和从状态索引进入的计划；目标预占按类型、目标和占位查。 | 交易明细拆表后不能扫完所有历史记录再过滤。验证第 6 节的目标占位索引与本人待付索引；扫描到期按 (status,expires_at,id) 分批。 |
| 站内信、积分、券、审计 | 按归属和实际排序查必要字段；对比通知 (owner_id,read_flag,created_at,id)、流水与券 (owner_id,created_at,id)、审计 (created_at,id)。 | 验证未读优先、同时刻分页、标记已读后重排和日志清理竞争，查询不得获取无权字段。 |

**订单分页（已确认）**：原 21、22 两个 POST 路径改为分页合同，取消全量模式，前后端和脚本一起切换。其他数组接口保持原合同。普通列表只按归属、状态和时间过滤时，先用索引取当前页 ID 再补展示字段，计数省掉展示关联。名称、类型、卖家参与过滤时，计数和取页先执行相同的筛选，之后才 LIMIT。深页跳过的记录不逐条补详情。计数与列表使用同一只读快照。

**模糊筛选**：保留 LOCATE 包含匹配。仓库名称低命中时可从版本筛选，再按版本索引关联明细、订单、本人批次和库存。高命中或小仓库对比先按本人过滤的计划；不能固定所有请求从版本开始。版本数、同名商品历史成交、无结果、同秒排序与总数均须复测。

**执行计划**：隔离库逐条保留参数分布、SQL 次数、实际扫描与返回行数、排序和临时表、索引大小、连接池等待、锁等待、事务提交及响应字节数。对慢查询在隔离库单独采集实际执行计划，不计入正常时延样本。每次只调整一组索引，再跑同场读写混合负载，保留查询收益与成交成本的前后数据。

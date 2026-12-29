# SnapBuy 后端重构方案：业务分包、统一登录、角色授权与工程规范

**状态：设计评审稿，未改代码、数据库、运行配置或前端。** 基线是 SnapBuy `develop` 工作区（HEAD `3b7f5d6`，含未提交的短信、预占及前端变更），参考本机 SpringBlade 5.1.0（`d5d42bc`）。以当前源码为准，不用旧文档里的接口数、Redis 默认值或早期需求覆盖现状。

**已确认**：保留普通用户 `USER` 和管理员 `ADMIN` 两个内置角色，支持新建运营、客服等角色，一人可兼任多个角色。两端共用手机号密码登录；保留注册短信，增加退出、刷新、强制下线和登录日志。按权限决定首页。以下数据库、接口及实施顺序为建议，待评审后实施。

**建议**：保留一个 Spring Boot 应用、一个本地事务边界和现有数据库技术栈。先在原业务上补权限与会话，再逐个迁移业务包。切换前要同时证明三件事：同等角色仍能完成原操作，新角色只获得指定能力，进行中的订单不会丢失或重复成交。配套 [接口权限与回归清单](SnapBuy接口权限与回归清单.md) 逐条映射现有 **16 个 Controller、56 条独立 POST 路径、59 个处理方法**，其中 `/api/admin/` 有 26 条路径、27 个处理方法（用户更新支持两种格式）。

**本次评审已确认**：环境分 `local / test / prod`，数据库独立选择；增加接口、业务、异常三类日志表和后台查询。写操作、慢请求和失败全记，普通查询采样，正常轮询和图片读取不入库。三类分别保留 **7 / 90 / 30 天**，按配置分批清理。登录日志、管理审计单独保存。目标共 **23 张表**（14 张业务表、6 张权限与会话表、3 张诊断日志表），详见[数据库重构设计](SnapBuy数据库重构设计.md)。第 8 节说明配置，第 9 节说明日志，第 10 节说明其他框架取舍，第 11 节是迁移顺序。下文标为“建议”或“示例”的数值用于验证，不属于已确定的生产参数。

**ID 与数据起点（已确认）**：按第 3.3 节统一生成雪花 ID，数据库、Java 业务层和接口均用字符串，支付与订单分别编号。重构版从空库初始化，不迁入旧数据。历史清理属于切换操作，本稿没有执行清库或变更配置。

配套 [前端改造方案](SnapBuy前端配套改造方案.md)：第 2 节列新增页面，第 3 节约定登录与会话恢复，第 4 节逐页对应原有路由，第 5 节说明预占支付联调。

## 1. 从 SpringBlade 具体借鉴什么

参考根目录 `C:/Users/30277/Desktop/blade/SpringBlade/src/main/java/org/springblade/`。下表左侧均为该目录下的实际代码，右侧为 SnapBuy 设计。

| 参考位置 | 本地实现 | SnapBuy 取舍 |
|---|---|---|
| `modules/system/{controller,service,service/impl,mapper,entity,dto,vo,wrapper}` | 先按业务分包，再在业务内分层；如 `IUserService → UserServiceImpl`、`UserWrapper` | 采用业务分包、接口和实现分离、输入输出分离。沿用本项目 `UserService` 接口名，避免为加 I 批量改名。 |
| `modules/system/entity/User.java:94`、`service/impl/UserServiceImpl.java:216` | 用户的 `roleId` 为字符串，可承载多个角色编号 | 保留多角色语义，改用关系表，便于唯一约束、反查用户和批量授权。 |
| `modules/system/service/impl/RoleServiceImpl.java:117`、`entity/RoleMenu.java`、`entity/RoleScope.java` | 事务内维护角色与菜单、数据范围、接口范围 | 先做角色与页面/动作的关系。接口绑定固定权限码，数据范围由业务查询约束；不引入可编辑 SQL、租户、部门或岗位。 |
| `modules/system/service/impl/MenuServiceImpl.java:77,133`、`mapper/MenuMapper.xml` | 多角色取菜单、补父节点、排序；按钮单独返回，支持顶部菜单交集 | 用户端与管理端分树；父目录只作展示。页面、按钮、非菜单路由分别处理。 |
| `modules/auth/controller/AuthController.java:58`、`granter/TokenGranterBuilder.java:40`、`RefreshTokenGranter` | 实际注册验证码、刷新和社交策略；纯密码策略虽有类，注册行被注释。`TokenUtil` 处理失败计数 | 拆为手机号密码登录、会话、访问上下文。短信仅用于注册，不改成登录验证码；不建通用授权工厂。参考项目 `logout` 方法是预留逻辑，本项目要实际撤销会话。 |
| `modules/system/controller/UserController.java`、`wrapper/UserWrapper.java` | 入口鉴权，按视图输出，补角色名称等展示信息 | Spring Security 做方法授权，服务校验所有者与字段范围；一次批查角色，不逐行访问数据库。 |

不直接引入 Blade 的 BOM、BaseController、统一返回类或鉴权协议。SnapBuy 的 [pom.xml](../server/pom.xml) 目标 Java 17、Spring Boot 3.3.5；参考工程目标 Java 21，并依赖 Blade 组件。仅为组织代码和授权换整套运行时，会使兼容问题与业务回归混在一起。首期沿用现有依赖。

## 2. 现状和要解决的具体问题

| 当前代码 | 重构时必须处理 |
|---|---|
| `SecurityConfig` 按路径判断 ADMIN；`JwtAuthenticationFilter` 经 `AccountAccessService` 批量查单一角色；各服务还有 `requireAdmin()` | 只改菜单或过滤器，客服仍会被业务层挡住。入口、业务方法、账号查询、异步分派和资料图片访问要一起迁移。 |
| `UserAccount.role`、`AuthDtos.UserView`、`UserListRow`、`UserAccountRepository.xml` 和前端 `web/src/permission.js`、`store/modules/user.js` 都依赖单角色 | 旧 role 由角色关联查询派生，保留接口字段，新增权限上下文。绝不能为了让运营进入后台就把他的旧角色伪装为 ADMIN。 |
| `DataInitializer.run` 每次把配置手机号对应的用户设为 ADMIN 并解封；同一类还初始化配置、旧挂单标记和示例商品 | 首先分离首次建管与日常启动。空库一次性初始化；重启不提权、不解封、不补回已撤销授权。 |
| `JwtServiceImpl` 签发自定义两段签名凭证，内容是用户 ID 和到期时间；现有前端退出只清本地状态 | 不能按已有标准 JWT 或已有服务端会话设计迁移。增加可撤销会话，明确旧令牌失效时点。 |
| `PaymentServiceImpl` 同时接触商品、挂单、账号、优惠券、回执和交易服务；`PurchaseServiceImpl` 另有按商品合批 | 两条路径均在使用，保留原事务、锁顺序、重试与回执。先迁接口与权限，交易最后迁。 |

## 3. 目标代码结构与业务所有权

```text
com.snapbuy
├─ common/                  响应、异常、通用分页；不放交易逻辑
├─ core/                    配置绑定、Security、MyBatis、启动迁移、请求追踪与日志采集
└─ modules/
   ├─ auth/                 登录注册、短信、会话、当前身份、登录日志
   ├─ system/               账号、资料、邀请关系、角色、菜单、授权
   ├─ product/              平台商品与可售量
   ├─ trade/                抢购、闲置、支付预占及跨模块交易协调
   ├─ order/                成交订单、历史查询、回执视图
   ├─ warehouse/            入库、拆单、挂单、归还、过户、转移
   ├─ benefit/              积分、优惠券、邀请分成、首售奖励
   ├─ notice/               站内信
   ├─ operation/            运营概览、业务设置、操作记录
   ├─ log/                  接口、业务、异常日志的批写、查询与保留策略
   └─ resource/             商品与资料图片、缩略图、原图
```

**以订单为例**：`modules/order/controller/OrderController` → `service/OrderService`（interface）→ `service/impl/OrderServiceImpl` → `mapper/InventoryOrderMapper` 与参数化 XML。`dto/AdminOrderQuery` 接收筛选，`entity/InventoryOrder` 对应表，`vo/OrderVO`、`AdminOrderVO` 分别对外，`wrapper/OrderWrapper` 只做批量结果的映射和字段裁剪。Controller 只依赖接口，不能调用 Mapper；简单模块不强制建空目录、基类或 Wrapper。

| 归属 | 从现有代码迁入 | 边界与禁止事项 |
|---|---|---|
| auth、system | Auth、SmsVerification、Jwt、CurrentUser、AccountAccess；User、Profile | system 持有 `user_accounts` 和邀请关系，向 auth 提供账号、有效权限批查。当前身份统一通过 core 中的 `SecureUtil.getUserId()` 和 `SecureUtil.getUser()` 静态读取（第 3.6 节），避免 system 反向依赖登录实现。管理人员与会员用同一用户 ID。 |
| product、resource | Product、ImageStorage | 商品持有 products 和不可变 product_versions，负责开抢时间、上下架、可售量与编辑限制；图片服务负责文件。资料图片先由 Profile 校验本人或对应授权，再读文件。 |
| trade | Purchase、PurchaseTransaction、Market、Payment、StockGate、RedisStockGate | 交易组织锁与提交，持有 `trade_details` 和 `payment_reservations`。对外仍有两种成交入口。超时任务调用与取消相同的终态流程，不能借管理员身份执行。 |
| order、warehouse | Order；Warehouse | `inventory_orders` 记录买家、成交件数、实付与首奖关联，回执由明细和订单还原；`inventory_batches` 记录入库归属，`inventory_items` 按批次记录可用量和独立挂单。 |
| benefit、notice | Points、Coupon、ListingReward；Notice | 积分流水和余额同事务；首奖按卖出前的取得订单判定，转移不重置。通知在成交或转移事务内写入；不依赖页面是否在线。 |
| operation | Dashboard、Config、OperationLog | 读模型允许专用聚合 Mapper，不改跨域数据。业务参数、日志写入通过小接口供其他模块调用，避免反向依赖整个管理服务。 |

**编码规则**

1. 业务内 `controller → service 接口 → impl → mapper/repository → entity`；跨模块只用对方明确公开的接口或只读投影。现有批量写入仓储保留专用适配器；先原样搬动，再逐项收口，禁止把批处理换成逐条 CRUD。商品删除和库存调整需要判断预占时，由交易层提供窄只读查询契约，不让产品或仓库反调完整支付服务形成循环。
2. 继续用 MyBatis-Plus，普通查询用条件构造器，批量写入、锁和聚合用 `#{...}` 参数化 XML。移动 Mapper 必须同步修改 `namespace`、`resultType`、嵌套 DTO 类名、扫描路径和测试引用。保留 `SensitiveDataHandler`、`autoResultMap` 和原更新策略，不能把空值清除变成忽略更新。
3. 服务用构造器注入。业务错误统一 `BusinessException`，`ApiResponseAdvice` 封装 `{code,message,data}`，图片流保持原格式。所有业务请求 POST，参数只放 JSON 或 multipart 请求体；认证继续用 Bearer，不传当前人的角色、菜单、用户 ID 来证明身份。
4. 仅迁包不改 JSON 类型；第 3.1 节业务类型与状态用整数，第 3.3 节所有记录 ID 按字符串传输。金额和积分用 BigDecimal，保留当前精度。待支付时间用 UTC、到期时间返回毫秒；开抢时间及七天报表保留原业务日边界，挂单版本保留微秒。
5. 批处理工作线程显式传入已认证的买家 ID，提交前再次确认账号状态；保留异步响应上下文。跨模块事务由最外层业务方法持有，不改用异步发奖或分布式事务。初始化和定时任务单独放置，不伪装成普通业务 Service。

### 3.1 业务类型和状态的数字编码（已确认，待实施）

业务类型与状态：数据库存整数，接口的请求、响应、列表、详情、筛选和批量对象统一用 JSON 整数，页面只显示中文。例：平台抢购入库，`inventory_batches.source_type = 1`，接口返回 `{"sourceType":1,"status":1}`，我的仓库显示“平台抢购 / 在库”。下文的 OWNED、PENDING 等英文名是代码语义或迁移前旧值，不是新接口的字符串取值。仓库三种来源按确认值执行；其余编号为本版拟定对照表，实施前用历史值清单核对。

| 业务域 / 字段 | 数字与含义 | 约束 |
|---|---|---|
| 库存来源 `inventory_batches.source_type → sourceType` | 1 平台抢购 FLASH_SALE；2 购买闲置 MARKETPLACE；3 转移库存 TRANSFER；99 历史库存 LEGACY | 99 只读历史，不是第四种新来源。转回仍为 3，拆分、下架和释放保留来源。 |
| 订单类型 `trade_details.order_type → orderType` | 1 平台抢购；2 闲置交易；99 历史订单 LEGACY | 转移不修改原订单；3 不能作订单类型。 |
| 预占类型 `trade_details.order_type → orderType` | 1 平台抢购；2 闲置交易 | 只收 1、2；支付和订单读取同一明细，不重复存类型。 |
| 库存状态 `inventory_items.status` | 1 在库 OWNED；2 已上架 LISTED；3 已移除 REMOVED | 2 且下线为下架待结算，不能显示成可转移的在库商品。 |
| 支付状态 `payment_reservations.status` | 1 待支付 PENDING；2 已支付 PAID；3 已取消 CANCELLED；4 已超时 EXPIRED | 只能从 1 进入一个终态；支付、取消、到期任务、查单共用。 |
| 上架奖励 `listing_reward_type → rewardType / listingRewardType`、首奖记录 | 1 积分 POINTS；2 优惠券 COUPON | 未选择为 null；发放状态独立，不用 0 代替未选。 |
| 券来源 `coupons.source` | 1 管理员发放 ADMIN；2 闲置售出奖励 LISTING_SALE_REWARD | 不能与库存来源共用字典。 |
| 积分变动 `points_ledger.change_type → changeType` | 1 抢购抵扣 PURCHASE_SPEND；2 抢购奖励 PURCHASE_REWARD；3 邀请奖励 INVITE_REWARD；4 管理员发放 ADMIN_GRANT；5 闲置售出奖励 LISTING_SALE_REWARD；6 预占 PAYMENT_HOLD；7 释放 PAYMENT_RELEASE；99 历史上架返还 LISTING_FEE_RETURN | 余额变动方向仍按流水金额，99 不开放新写入。 |
| 商品状态 `saleStatus` 与对应筛选 | 1 待开抢 SCHEDULED；2 正在开抢 ON_SALE；3 已售罄 SOLD_OUT；4 已下架 OFFLINE | 按上下架、余量和时间实时算，不另存易过期的状态列。闲置页筛选用库存状态。 |
| 用户状态 `status` 与对应筛选 | 1 正常 active；2 已封禁 banned；3 已注销 deleted | 注销优先，新库只写 user_accounts.status，旧 banned、deleted 由其派生。 |
| 二值状态及标记 | 0 否 / 下架 / 未读 / 未使用 / 停用；1 是 / 上架 / 已读 / 已使用 / 启用 | online、banned、deleted、used、readFlag、listingRewardGranted、enabled、visible、builtin 等输出为 0/1；`active_slot` 在交易明细表作为唯一约束占位，保留 1/null。 |
| 菜单 `side / kind` | side：1 用户端、2 管理端；kind：1 目录、2 页面、3 动作 | 角色、菜单、父子节点及两张关联表在数据库用 `VARCHAR(19)` 关联，接口用字符串 ID，不能用显示名称或枚举序号关联。 |
| 管理操作 `admin_operations.action` | 1 编辑用户、2 封禁用户、3 恢复用户、4 注销用户、5 发放积分、6 发放优惠券；11 创建商品、12 修改商品、13 删除商品、14 上架商品、15 下架商品；21 转移库存、22 调整库存、23 强制上架、24 强制下架、25 移除库存；31 更新设置、32 维护角色、33 维护菜单、34 角色授权、35 分配角色、36 强制下线 | 类型与详情分开，原操作内容保留；旧记录无详情时按动作码转中文，不能把数字拼入详情。 |
| 登录事件与日志分类 | 登录事件：1 登录、2 退出、3 刷新失败、4 强制下线；结果：0 失败、1 成功。接口分类：1 WRITE、2 QUERY、3 POLL、4 IMAGE_READ | 业务日志模块、动作、目标类型、异常来源等固定分类同样注册数字码；前后状态按目标对象所属字典解释。错误标识、异常类名、日志描述保持文本。 |

**实现约束**：按业务域定义有固定 code 的 Java 枚举，使用 MyBatis-Plus 枚举映射与显式 JSON 数值转换，不用 ordinal，也不把数据库列改成存数字字符的 VARCHAR。数值列建议用 SMALLINT，二值字段限制为 0/1。枚举码发布后不改义、不复用。角色编码、权限码、路由键、配置键及业务错误标识继续用稳定字符串，角色不是固定的两值枚举。数字类型码与长订单号的序列化规则分开。

**输入规则**：可选筛选项缺省或 null 表示不限，0 是有效二值条件。空串、`all`、数字字符串、布尔值、未登记数字及非整数不能当成合法枚举或静默放宽查询；必填缺失拒绝。multipart 的文本字段只接受合法十进制码并按同一字典转换。非法输入不改库存、资产或订单。旧字符串只在明确的迁移适配层转换。

### 3.2 空库初始化与切换顺序

正式方案采用新库直接建表，不做历史自增 ID 映射、旧字段双写或旧账号导入。使用独立 Redis 前缀并让旧会话失效，禁止旧客户端继续提交缓存中的编号。初始化只写入必要配置、内置角色、菜单和初始管理员。重复启动不清库、不重复建管。以下存量兼容项只用于隔离样本验证，不能在启动时自动执行。

1. **盘点**：以 [现有表结构](../server/src/main/resources/schema.sql) 和副本中各字段的实际去重值、空值、条数为准。按字段显式映射；历史 LEGACY 与 LISTING_FEE_RETURN 单独保留，不能把任意未知值改为 99、0 或平台抢购。未知或来源不清的行列出并阻断切换。核实转回原持有人的库存仍为 3，禁止仅按持有人是否等于原买家推断来源。
2. **建表**：直接创建整数类型码、状态列与字符串雪花主键。兼容样本按字段转换后使用新生成的测试 ID 关联，禁止直接对英文或中文执行数值强转。
3. **读写同步**：实体、DTO/VO、筛选参数、[旧库存补数据](../server/src/main/java/com/snapbuy/service/InventoryOrderMigration.java)、[批量成交](../server/src/main/resources/mapper/PurchaseBatchMapper.xml)、[订单与预占](../server/src/main/resources/mapper/PaymentRepository.xml)、[库存查询](../server/src/main/resources/mapper/InventoryRepository.xml)、用户和商品筛选及统计都要改。保持索引及唯一性，尤其是迁至 trade_details 的 `(buyer_id,order_type,target_id,active_slot)`，不允许字符串和数字产生两笔有效预占。Redis 同一商品继续使用同一库存键，不能因为编码切换分成两套计数。
4. **联调与回退**：先冻结中英文旧值和数字码样例，再对照切换前后分类数量、订单金额、库存批次、冻结资产、待支付截止时间和首奖资格。前端、接口、脚本与测试样例按同一合同切换；旧标签页需更新后才能提交新写入，不把两种类型混发给同一版页面。回退只用能读取已写数字码并保留交易和授权的兼容版本，不清表、不重算成交、不重置待支付。

### 3.3 统一雪花 ID（已确认，待实施）

**雪花算法发号，字符串存储。** 生成器产生正的 64 位有符号整数，在发号边界一次转为无前导零的十进制字符串。数据库所有雪花主键及引用列统一用 `VARCHAR(19)`，Java 实体、服务、Mapper、DTO 和 VO 使用 `String`，接口原样传输。引用已有记录时复制原 ID，不给外键重新发号。业务类型和状态仍用整数。

| 范围 | 现状与实施要求 |
|---|---|
| 8 张自增表 | [表结构](../server/src/main/resources/schema.sql) 中 `user_accounts、products、inventory_items、coupons、points_ledger、notices、admin_operations、purchase_receipts` 使用自增。回执由交易明细取代。新库取消 AUTO_INCREMENT，实体去掉 IdType.AUTO，普通插入通过 MyBatis-Plus 的 ASSIGN_ID 与统一 IdentifierGenerator 发号。 |
| 订单、支付和批次 | [订单](../server/src/main/java/com/snapbuy/service/impl/OrderServiceImpl.java)与[预占](../server/src/main/java/com/snapbuy/service/impl/PaymentServiceImpl.java)已经使用 IdWorker。统一改走同一生成器。支付、订单、商品版本、交易明细、库存行各有独立 ID。每次新入库批次单独生成 batch_id，拆分和归还按第 7.2 节继承。 |
| 权限、会话及诊断 9 张表 | 角色、菜单、两张授权关联表、会话、登录日志及三张诊断日志的行主键全部用雪花 ID。业务事件 event_id 首次产生时发号，补写用原值。内置角色及菜单按唯一 code 初始化，关联时取真实 ID；重复启动不重新发号覆盖原记录。 |
| 非记录编号 | `business_config.config_key` 是有业务语义的配置键，没有待生成的 ID。邀请码、短信验证码、客户端 requestId、链路 traceId、令牌、图片文件名各按原用途生成，不替换成行主键。 |

**所有写入走同一实例。** 初始化、定时任务、普通 Mapper、显式预分配和批量 XML 共享进程内同一发号器及序列。创建时不接受客户端指定新主键。[批量抢购 XML](../server/src/main/resources/mapper/PurchaseBatchMapper.xml) 目前靠 useGeneratedKeys 回填库存 ID，另有回执、消息、积分流水省略主键。改为入库前逐行分配并显式插入 id，按本次成交对象绑定交易明细、订单、批次和库存，移除回填及对应的仓储层假设。不得用首号加偏移量推算后续 ID，不依赖插入顺序或连续性。

**关联与查询**：主键与对应的外键、批次号、事件号、审计目标及唯一索引中的 ID 列使用相同长度、字符集和排序规则。MySQL 8 建议用 `ascii_bin`，H2 验证相同的数字字符顺序。批量 XML 的 paymentId、couponId 等可空参数按 `jdbcType=VARCHAR` 绑定；查询、JOIN 和 IN 均按字符串匹配，不对索引列做数值转换。会话中的用户 ID、Redis 键和日志目标 ID 也保留原串，时间戳、数量和计数器不改。

**加锁与排序**：[预占与结算](../server/src/main/java/com/snapbuy/service/impl/PaymentServiceImpl.java) 当前用数值大小判断先锁哪个账号，[批量抢购](../server/src/main/resources/mapper/PurchaseBatchMapper.xml) 按数据库 ID 排序。改造后所有多账号写入统一按 ID 的字典序升序加锁，Java 使用 `String.compareTo`，数据库使用相同字符顺序；验证实际取锁顺序一致。列表按业务时间排序，ID 只用于同时间的稳定排序，不以字符串大小推断成交先后。

**怎样控制重复风险**

1. 建议沿用 MyBatis-Plus 雪花位布局，固定纪元，节点由 `datacenterId + workerId` 组成（各 0–31），每节点每毫秒 12 位序列。部署为所有可能写同一数据域的实例独占分配节点，包括滚动升级、后台任务和离线初始化；不靠 IP 猜测或随机分配。节点准入与每个节点的安全时间上界必须跨进程、重启生效；建议由部署层独占节点并持久化预留时间窗口，先保存窗口再发号。未确认独占、节点被占用或时间记录异常时拒绝发号，不能只靠进程内锁。
2. 同毫秒序列耗尽等待下一毫秒，不循环重用；回拨暂停发号，重启复用节点须超过上次预留上界。超出规定等待时间则拒绝写入并告警，不降级到自增、随机数或时间戳。时间线按业务时间排序，ID 只用于同时间排序。数据库主键冲突回滚相应事务并告警，禁止覆盖旧行或换号盲重放。
3. **跨业务引用才加业务标识**：统一交易明细使用 `(order_type,target_id)` 区分平台商品与闲置库存；管理审计增加数字 `target_type` 搭配 `target_id`，业务日志沿用 `target_type + target_no`。例如同一编号按用户或商品查询时必须限定目标类型。允许同一目标多条日志，不对此二元组加唯一限制。业务标识不能解决同表主键冲突，也不拼进雪花 ID。
4. **业务防重**：保留手机号、邀请码、角色与菜单编码、授权关系、买家与 requestId、有效预占等唯一约束。请求重试先按原业务键查结果，不用新生成的 ID 判断是否同一笔交易。一步成交按 trade_id，预占成交按唯一 payment_id 取原订单。首奖仍按取得订单判定。

**支付号与订单号分离**：[平台结算](../server/src/main/java/com/snapbuy/service/impl/PurchaseTransactionImpl.java) 目前将 hold.id 赋给订单，[闲置结算](../server/src/main/java/com/snapbuy/service/impl/MarketServiceImpl.java) 会用 paymentId 覆盖订单 ID。两处均取消复用。预占生成支付号；确认成功时生成独立订单号，`inventory_orders.payment_id VARCHAR(19) NULL UNIQUE` 关联 `payment_reservations.id`。同一事务内登记关联、完成支付状态和入库等变更，失败一起回滚。旧一步成交没有预占，payment_id 为 null；取消、超时不建订单。支付响应和查单按关联返回 orderId，不要求后台或前端猜测编号。 支付与订单各以唯一 trade_id 引用同一条明细，订单的 (payment_id,trade_id) 复合外键防止串单。

**接口边界**：请求、响应、嵌套对象、ID 数组和精确筛选里的记录 ID 一律用十进制字符串，含用户、角色、菜单及关联 ID；可空引用使用 null。服务端仅接受 1 至 19 位 ASCII 数字，首位不能为 0，最大值为 `9223372036854775807`。拒绝 JSON 数字、空白、前导零、浮点、科学计数法、负数、0 和越界值。multipart 同样校验文本。类型、状态、数量、分页和时间戳仍为数值。全链路验证 `"2000000000000000000"` 和 `"2000000000000000001"` 分别指向不同记录。 后台订单搜索的 orderId 是订单号包含匹配文本，允许含前导零的数字片段（如 "001"），不按完整 ID 解析；个人订单精确定位、详情和写操作仍严格校验完整 ID。请求防重号 requestId 是客户端业务键，不按雪花号校验。

### 3.4 数据库去重与查询边界

按[数据库重构设计](SnapBuy数据库重构设计.md)执行。原 11 张业务表保留 10 个表名，purchase_receipts 由 trade_details 取代，新增 product_versions、inventory_batches 和 buyer_spending。平台一步、闲置一步和两类预占共用明细；交易时名称、图片按不可变版本取。订单、支付、库存不再复制商品资料。仓库按库存行 → 批次 → 取得订单 → 明细 → 版本查询，接口由服务端一次组装。保留原响应中的回执、库存 ID、订单号、支付号及时间语义。

按[表结构性能评审](SnapBuy表结构性能评审.md)保留订单 buyer_id 与库存 owner_id、received_at，复合外键保证与交易明细、入库批次相符。两端订单直接按索引分页，仓库归还仍看 batch_id。新增买家实付汇总由成交事务维护，失败回滚；写入压测、对账及接口性能通过再启用。

### 3.5 全表逻辑删除与创建、修改信息（已确认，待实施）

#### 3.5.1 SpringBlade 5.1.0 的实际填充流程

按本机 `pom.xml` 和 `cp.txt` 定位到 `blade-starter-mybatis-5.1.0.jar`，用 `javap -p -c` 核对 `org.springblade.core.mp.base.BaseServiceImpl` 和 `org.springblade.core.mp.BladeMetaObjectHandler`，用 `javap -p -v` 核对 `BaseEntity` 与批量方法引用。**这四个字段由公共 Service 在写库前赋值。** 该版本的 `BladeMetaObjectHandler.insertFill` 和 `updateFill` 都直接返回，不能把实体模板支持 `FieldFill` 当作这里的实际填充机制。

以公告为例：`modules/desk/entity/Notice.java:38` 继承 `BaseEntity`，`NoticeServiceImpl.java:31` 继承 `BaseServiceImpl`。`NoticeController.java:90、99` 分别调用 `save`、`updateById`。数据库列见 `doc/sql/blade.mysql.all.create.sql:297–301`。

| 入口 | 写库前的处理 | 随后执行 |
|---|---|---|
| `save` | `resolveSave` 取一次 `SecureUtil.getUser()`。有登录人时用 `user.getUserId()` 同时设置 createUser、updateUser；用一次 `DateUtil.now()` 同时设置 createTime、updateTime。 | `super.save` |
| `updateById` | `resolveUpdate` 有登录人时设置 updateUser，调用 `DateUtil.now()` 设置 updateTime。方法本身不改写 createUser、createTime。 | `super.updateById` |
| `saveBatch`、`updateBatchById` | 分别遍历实体逐个执行 `resolveSave`、`resolveUpdate`。 | 对应父类批量方法 |
| `saveOrUpdate` | 实体 ID 为空走 `save`，否则走 `updateById`。 | 复用上面两条路径 |

两个 resolve 方法在没有登录人时跳过人员赋值，仍填写时间。新增还会在有登录人时取首个部门，status 为空时设为 1，isDeleted 设为 0。逻辑删除 `deleteLogic` 直接委托 `super.removeByIds`，没有经过 `resolveUpdate`。直接调用 Mapper 或自定义 XML 也不会自动经过这两个 Service 方法。

#### 3.5.2 SnapBuy 的字段映射与写入规则

**现状**：SnapBuy 现用注入式服务，尚无该静态入口：[JwtAuthenticationFilter](../server/src/main/java/com/snapbuy/security/JwtAuthenticationFilter.java) 将验证通过的用户 ID 写入 Spring Security 上下文，[CurrentUserService.currentId()](../server/src/main/java/com/snapbuy/service/impl/CurrentUserServiceImpl.java) 直接读取，未登录抛 401。当前返回 Long。现版尚未统一自动填充或过滤逻辑删除。

**重构规则**：全部 23 张表共用[数据库设计第 1.1 节](SnapBuy数据库重构设计.md)的五列。由服务端赋值，业务请求不能指定或覆盖。

| BladeX 属性 / 数据库列 | SnapBuy 列 | 新增（用户 A、时间 T1） | 修改（用户 B、时间 T2） |
|---|---|---|---|
| createUser / create_user | created_by | A 的用户 ID | 保留 A 的用户 ID |
| createTime / create_time | created_at | T1 | 保留 T1 |
| updateUser / update_user | updated_by | A 的用户 ID | B 的用户 ID |
| updateTime / update_time | updated_at | T1 | T2 |

**填充位置**：沿用上表的赋值规则。SnapBuy 的 [ProductRepository.save](../server/src/main/java/com/snapbuy/repository/ProductRepository.java) 直接调用 Mapper，[抢购合批](../server/src/main/resources/mapper/PurchaseBatchMapper.xml) 走专用 XML。仅继承 BladeX 的 Service 基类会漏填这些路径。因此普通实体仍由下述填充器处理，特殊写入显式绑定，单次写入只取一组人员和时间，避免在两层重复赋值。新记录可能已预分配雪花 ID，必须按业务意图明确执行 INSERT 或 UPDATE，禁止仅凭 ID 非空判为修改。

1. **身份来源**：已认证业务与填充器统一调用 `SecureUtil.getUserId()`（第 3.6 节），不调用会查库的 `current()`。管理员为用户操作，记录管理员的用户 ID，不取目标用户、角色或会话 ID。需要登录的写入缺失身份时拒绝；仅明确的匿名事件和无人值守任务允许无操作者。异步写入在提交任务前捕获操作者，合批按请求逐行传递，不从工作线程推断身份。
2. **实体写入**：公共实体的创建字段标注 `FieldFill.INSERT`，修改字段标注 `FieldFill.INSERT_UPDATE`。统一注册 MyBatis-Plus `MetaObjectHandler`：`insertFill` 用同一用户 ID 和时间初始化两组字段，`is_delete=0`；`updateFill` 实际变更时强制覆盖旧修改人和时间，创建字段的 `updateStrategy` 设为 `FieldStrategy.NEVER`，禁止将创建列写入 UPDATE 的 SET 子句。系统任务修改需显式写入 NULL 修改人，不能留下上次操作者。库存报价版本沿用 updated_at，expectedUpdatedAt 只用于比对，遵守挂单版本递增规则。
3. **特殊写入**：无实体的条件更新、逻辑删除、自定义 XML、批量写、汇总累加和初始化由同一套服务端规则生成参数，Mapper 显式写入对应列。新增一次绑定四列；修改只写修改人和修改时间，逻辑删除同时写 `is_delete=1`；汇总首次插入和后续累加分支分别遵守新增和修改规则。不得假设实体填充器会处理这些路径。

**所有查询均限定未删除**。公共实体用 `@TableLogic(value="0", delval="1")` 映射 `is_delete`，核对 MyBatis-Plus 生成的 SQL；自定义 XML 和注解 SQL 对每个表别名显式加 `is_delete=0`。分页与总数共用筛选条件，左连接右表条件写在 ON 内。登录、鉴权、锁定读取、汇总、历史查单和任务扫描同样执行，不提供跳过过滤的通用开关。

更新和逻辑删除也限定未删除；删除在同一事务更新标志、修改人和修改时间。授权重授只允许按原唯一键定向恢复关系，不查询已删行。过期诊断日志按保留策略分批清理。排序字段在后端白名单内映射，时间相同按主键稳定排序。

### 3.6 按 BladeX 方式获取当前登录人（待实施）

参考 SpringBlade 的 `core/secure/utils/SecureUtil.java:118、218`：静态 `getUserId()` 调用 `getUser()`，后者先读当前请求属性，缺失时从认证信息构造 BladeUser 并缓存到本次请求。其 `modules/system/service/impl/UserServiceImpl.java:139` 修改本人资料时直接使用该 ID。

SnapBuy 在 `com.snapbuy.core.secure.utils.SecureUtil` 提供同名静态入口。订单、仓库、抢购、支付、个人资料和公共字段填充器按以下方式取值，无需传入 request 或注入用户服务：

```java
String userId = SecureUtil.getUserId();
```

- **一次认证，请求内复用**：按第 5 节校验访问凭证、会话、账号、网络和有效授权后，认证过滤器将只读的 `SnapBuyUser` 设为 Spring Security 的 principal。`getUser()` 优先取当前请求属性，未缓存时只从本次已认证的 principal 取得并放回请求属性。复用同一个对象，不重复解析令牌、不额外查库。工具类不持有静态用户变量，不跨请求缓存身份。
- **身份边界**：`getUserId()` 返回该对象的字符串用户 ID。无当前请求或无已认证用户时 `getUser()` 返回 null；需要身份的 `getUserId()` 抛 `BusinessException`（401），不沿用参考工程的 -1 占位。注册和登录签发阶段按已创建或已核验的账号赋值，匿名和系统写入按第 3.5 节执行。
- **迁移**：将原 `current.currentId()` 调用统一换成静态入口，移除仅为取 ID 的服务注入。查询完整资料、权限检查和业务锁仍由相应服务负责。本人查询强制使用当前 ID；管理员操作他人时目标 ID 单独传入，操作者始终取当前登录人。合批在入队前取得 ID，异步任务使用显式传递的身份。

## 4. 用户、角色、菜单、按钮如何关联

```mermaid
erDiagram
    USER_ACCOUNTS ||--o{ SYS_USER_ROLE : "拥有"
    SYS_ROLE ||--o{ SYS_USER_ROLE : "分配给"
    SYS_ROLE ||--o{ SYS_ROLE_MENU : "授予"
    SYS_MENU ||--o{ SYS_ROLE_MENU : "授权节点"
    SYS_MENU o|--o{ SYS_MENU : "父子节点"
    USER_ACCOUNTS o|--o{ USER_ACCOUNTS : "直接邀请"
    USER_ACCOUNTS ||--o{ AUTH_SESSION : "登录会话"
    USER_ACCOUNTS o|--o{ AUTH_LOGIN_LOG : "登录事件"
```

**两套关系独立**：A 用 B 的邀请码注册，`A.inviter_id=B.id`，只影响下级查询和直邀分成。B 是管理员或客服，A 仍只获得 USER。A 后来被分配运营角色，不改变邀请人、历史订单、积分、仓库或上下级关系。

### 4.1 权限与会话新增 6 张表（另 3 张日志表见第 9 节）

业务域按第 3.4 节重整为 14 张表，主键生成按第 3.3 节调整。下表是逻辑设计，不是已执行的 DDL。下表均含第 3.5 节的五个公共字段，重复列名只建一次；新表需要同时在 H2 和 MySQL 8 验证。

| 表 | 主要字段、约束 | 用途 |
|---|---|---|
| `sys_role` | `id, code UNIQUE, name, builtin, enabled, version` | 内置 USER、ADMIN；自定义角色编码固定，名称可改，停用保留历史。 |
| `sys_user_role` | `id` 主键，`user_id, role_id` 联合唯一，反向索引 `(role_id,user_id)` | 一个账号多个角色；按角色查成员。注册和 USER 绑定同事务。 |
| `sys_menu` | `id, parent_id, side, kind, code UNIQUE, name, route_key, icon, sort, visible, enabled, version`；索引 `(side,parent_id,sort)` | `side=1/2`；`kind=1/2/3`。页面和动作的 code 是稳定权限码。路由键只引用已发布的页面。 |
| `sys_role_menu` | `id` 主键，`role_id, menu_id` 联合唯一；反向索引 `(menu_id,role_id)` | 角色获准访问的页面及操作；不在用户上叠加个人特权。 |
| `auth_session` | `id, user_id, access_digest UNIQUE, refresh_digest UNIQUE, access_expires_at, refresh_expires_at, revoked_at, revision, created_at`；索引 `(user_id,revoked_at)` | 每次登录一条，可独立撤销，刷新原子换代。仅存令牌摘要，不存明文。 |
| `auth_login_log` | `id, trace_id, user_id 可空, account_mask, event, result, reason_code, ip, created_at`；索引 `(user_id,created_at)`、`(created_at,id)` | 登录成功/失败、退出、刷新失败、强制下线；失败时用户可能不存在。授权变更另写原 `admin_operations`。 |

### 4.2 授权规则及操作示例

| 角色 | 可见后台与示例操作 | 明确边界 |
|---|---|---|
| USER（内置） | 无后台；用户端大厅、商品、闲置、仓库、订单、资产、资料、站内信及结算 | 仅本人数据及正常交易允许查看的对手方字段。 |
| ADMIN（内置） | 现有全部后台页、用户端能力，以及新增系统管理；初始化时绑定 USER + ADMIN | 显式绑定已审核权限码，不用万能通配符。不能跳过库存、订单、封禁、网络和审计规则。 |
| 商品运营（示例） | 商品列表、上传、发布、编辑、上下架；可单选概览 | 默认没有删除商品、发放资产、管理角色和操作库存权限。 |
| 订单客服（示例） | 订单管理、查询用户、查库存，可选查看下级 | 默认不返回完整手机号及敏感资料，无改密、封禁、转移、发券权限。 |

1. 管理员在「系统管理 → 角色管理」新建角色，默认无授权。勾选页面与操作（如商品列表、发布、上传），保存时校验操作与页面配套、节点可用、不能跨端挂接或成环。目录只补祖先，不自动授予兄弟页、所有子按钮或接口。隐藏只影响显示；停用才阻断节点及其下属权限。
2. 在「用户与库存 → 分配角色」按用户 ID 绑定多个角色，展示昵称和手机号辅助确认。查询角色列表时返回已选项。提交完整集合、版本和原因，事务内锁定目标账号并校验当前集合版本，计算增删差异、写关联和操作日志。版本可由当前关联集生成；并发覆盖返回冲突并要求重读。
3. 仅内置 ADMIN 可维护角色、菜单、授权和强制下线；这些权限保留给 ADMIN，不允许授给自定义角色。不可自改管理身份、封禁/注销自己或移除最后一名有效管理员，最后一名检查需串行。内置角色代码和必要权限受保护；停用自定义角色立即排除，删除前必须解除绑定。能编辑会员资料不代表能改密、修改登录手机号或操作管理员账号。
4. 角色表 `sys_role.user_access/admin_access` 独立控制终端，接口传 0/1。内置 ADMIN 固定 1/1，USER 固定 1/0；新注册默认绑定 USER，非管理员可取消；内置管理员保留 ADMIN 和 USER。账号分配时必须至少有一个启用角色开通终端，停用角色或关闭两端不得让关联账号失去最后一个终端。仅管理端账号可登录、续期、使用授权后台功能，不可访问用户端交易和个人业务接口。新自定义角色默认 0/0，按角色过滤未开通端的授权，再合并启用角色。管理端准入即适用整账号网络限制。`home` 只决定导航：管理端优先可见概览、其次首个可见授权页、再到 `/admin/empty`，不补授概览；未开通管理端进 `/user`。
5. 前端依据 `routeKey` 在现有路由白名单中映射组件，按钮按 `permissions` 显示。后端依据同一权限码执行方法授权，数据查询继续限定买家、持有人、消息接收人。`/api/admin/**` 先校验后台准入与网络，再逐方法校验；未知接口默认不放行。公开接口严格列清单，详见附表。
6. 首版数据范围固定为「本人 / 业务允许的交易信息 / 有对应后台读权限的全量」。明文联系方式、敏感资料、重设密码另设动作，列表、详情、搜索结果、统计、图片流、编辑回显都执行相同字段规则。无权字段不写回，不把脱敏值覆盖原数据。角色变化只影响授权，不影响资产归属和自动到期释放。

**举例**：一名普通用户兼任商品运营和订单客服，拥有 `product:read`、`product:create`、`product:image`、`product:online`、`order:read`，可查订单和发布含图片的商品。移除运营角色后，下一次请求失去商品管理能力，保留订单管理，个人仓库仍可正常使用。上述示例假设网络准入通过。

## 5. 统一登录、刷新与退出

**已确认的网页会话范围**：仅保留当前标签页登录。页面刷新可恢复，正常关闭后重新打开需要登录。凭证对和两项到期时间放在当前标签页 sessionStorage，身份和授权只保存在内存；切换时清理旧版 localStorage 登录信息。服务端不依赖关闭事件撤销会话，按到期、退出和强制下线处理。浏览器复制标签或恢复已关闭会话的边界见前端方案第 3 节。

```mermaid
sequenceDiagram
    participant C as 客户端
    participant A as 认证服务
    participant S as 账号与授权服务
    participant D as 数据库
    C->>A: POST /api/auth/login 手机号、密码
    A->>S: 核验密码、账号状态、有效角色、后台网络条件
    S-->>A: 用户ID、可访问端、菜单与动作
    A->>D: 创建会话、写登录结果
    A-->>C: token、user、refreshToken、到期时间、access
    C->>A: 业务请求 + Bearer token
    A->>D: 批量查有效会话、账号状态、当前授权
    A->>A: 认证通过，绑定当前请求身份供 SecureUtil 读取
    A-->>C: 授权通过后由业务服务校验归属并响应
    C->>A: POST /api/auth/refresh
    A->>D: 重验状态及网络，条件更新会话代次
    A-->>C: 新凭证对、到期时间、user 和最新权限上下文
    C->>A: POST /api/auth/logout
    A->>D: 撤销当前会话并记录
```

- **注册**：手机号唯一、密码、全汉字昵称可重复、有效未封禁邀请人、验证码、生成专属邀请码，原 JSON/multipart 入口均保留。短信继续读 YML 的 local / 阿里云 SendSms 配置，项目校验验证码，沿用现有内存限频与失效规则。新用户不接受注册表单传入的角色。注册自动登录复用同一会话签发逻辑。
- **登录**：保留 BCrypt 和原密码散列，不要求重置。复用可信代理下的后台网络校验；按账号和来源限频，阈值配置化，失败事件即使认证事务失败也能记录。不记录密码、验证码、令牌原文、银行卡或收款码。
- **网络限制（已确认）**：已启用后台网络限制时，对内置 ADMIN 及具备有效后台权限的自定义角色账号，按整个账号判定，不能切换 USER 身份继续。登录、上下文、刷新及两端所有需要身份的请求统一复核；网络切换或普通用户刚获得后台权限后，在不允许的网络上下一次认证请求即拒绝。服务端明确返回区别于普通权限不足的业务码（拟 `ACCOUNT_NETWORK_DENIED`），前端停止请求、清当前登录并提示从允许的网络重登，不刷新、不回落用户端。普通 USER 不受该限制；不因此撤销其他合规网络上的独立会话或取消预占。公开商品数据仍按公开接口处理。
- **会话**：建议沿用 Bearer 传输，内部改为高强度随机不透明凭证，访问和刷新用途分离，库中仅保存摘要。理由是每次原本就查账号状态，联查会话可满足即时撤销且不引入 JWT 新依赖。单设备退出只撤当前会话；强制下线按目标用户撤销全部会话；改密、改登录手机、封禁、注销同事务撤销全部，解封不复活旧会话。
- **刷新**：访问过期返回 401，客户端合并并发刷新，一次换发一对新令牌。数据库以旧刷新摘要、未撤销、有效期和 revision 作条件更新，只有一次成功；旧刷新凭证不能再次使用。刷新需要再次校验当前角色与账号，绝不延长已撤销会话。仅业务权限不足的 403 触发一次权限重取。写操作不自动重放：预占按原 requestId 核对，付款和取消按支付记录 id 核对。
- **权限生效**：首版不做跨请求长期权限缓存。沿用 `AccountAccessService` 合并并发查询，按会话与角色集合批查有效状态、权限码；同请求复用，不逐接口加载菜单全树。菜单仅在登录、恢复、授权变化时返回。权限变更提交后新请求读新授权，后台写操作在事务内复核关键权限。Redis 库存缓存与认证分开；授权查询失败不能退回旧 ADMIN 权限。
- **前端配合点**：先保留旧 `token/user/role`、`/auth/me` 和旧端首页逻辑；新版从登录结果或 `/auth/context` 获取权限。旧页面尚未支持刷新时，访问凭证按原配置有效期签发；新版接好后再缩短，刷新凭证有效期单独配置。切换可撤销会话时安排一次重新登录，旧凭证不再接受，用户重登后可找回未过期预占。前端未接入新登录上下文前不开放自定义后台角色。

### 5.1 先处理会话，再判断是否重试（设计约束）

- 登录、注册、短信返回的错误在原表单处理，不进入续期。已登录接口要区分访问到期、会话失效、操作无权与系统故障。拟建的会话表只保留最新摘要，轮换后的旧凭证可能无法识别具体失效原因；不能要求每个 401 都能告知“管理员强退”。本次请求使用的是旧一代令牌时，前端先比对发起请求的会话和代次。
- 当前访问令牌到期、刷新令牌有效时，只允许同一会话在同一时刻发起一次换发。换发和撤销都针对同一行更新，换发不能解除撤销；管理员按用户撤销与登录签发、账号状态变更按同一账号串行。强制下线只覆盖撤销提交前已建立的会话，之后能否重新登录由账号状态决定。
- 退出时停止新业务请求。如已有换发则等待该次结果，仅用最新有效访问凭证调用 logout；若访问已到期则显式续期一次再退出，禁止退出拦截器反复递归。无论结果都清本地；换发响应丢失或无法联机时，不能向用户声称服务端已撤销。
- 单实例下，角色、授权、菜单或强制下线变更提交后，通过已认证的 POST 长连接发出失效通知。建立连接先发送 `ready` 和修订号，收到 `changed`、修订号不一致或断线重连后补查 `/auth/context`。推送不包含身份数据，也不替代服务端每次鉴权。
- 只读、无权、缺数据分别处理。仅 `dashboard:read` 不查操作记录；`product:create` 不含 `product:online` 时，服务端必须明确创建为下架状态，不能沿用 [现有商品创建逻辑](../server/src/main/java/com/snapbuy/service/impl/ProductServiceImpl.java) 省略 online 默认上架的行为。授权角色保存、菜单编辑与角色分配都按服务端版本校验，冲突不覆盖。所有涉及用户的写响应，包括发积分、封禁、解封，也按字段权限裁剪。

## 6. 新增接口草案与前端契约

原计划 22 条 POST 路径，另增 1 条权限通知流，含本人只读查单 1 条；下表省略 `/api`，参数在请求体内。除通知流外，成功返回 data，由全局处理器包装。每项实施时补 `scripts/curl-demo` 的成功、拒绝和关键边界示例。

| 路径 | 请求 / 返回要点 | 限制 |
|---|---|---|
| `/auth/context` | `{}` → 当前最小身份 + access；刷新页面恢复 | 当前会话 |
| `/auth/access-events` | `{}` → `text/event-stream`：`ready <revision>`、`changed`、`ping` | 当前会话，单实例 |
| `/auth/refresh` | `{refreshToken}` → 新凭证对、到期时间、user、access | 仅有效刷新凭证，不要求旧访问令牌仍有效 |
| `/auth/logout` | `{}` → 撤销本会话 | 当前会话，重复退出无副作用 |
| `/user/payments/status` | `{id}` 或 `{requestId}` 二选一 → 本人单条 Payment，沿用字符串支付号 id，增加已成交订单号 orderId（其余状态为 null）、锁定金额、状态、expiresAt 和 serverTime | 本人只读，关联 payment_reservations、trade_details 和已成交订单，不另建查单表；不触发结算、释放或续时 |
| `/admin/system/sessions/revoke` | `{userId,reason}` → 撤销数 | `session:revoke`，ADMIN 专属 |
| `/admin/system/login-logs/page` | 时间、结果、掩码账号或关联用户 ID 筛选及分页 → 脱敏日志；同掩码可能多条，失败记录允许无用户 ID | `login-log:read` |
| `/admin/system/logs/api/page`、`/admin/system/logs/api/detail` | 分页、详情：路由、结果、耗时、追踪号 | `log-api:read` |
| `/admin/system/logs/business/page`、`/admin/system/logs/business/detail` | 分页、详情：模块、动作、业务单号、追踪号 | `log-business:read` |
| `/admin/system/logs/error/page`、`/admin/system/logs/error/detail` | 分页、详情：异常类型、定位信息、追踪号 | `log-error:read`，堆栈摘要另验 `log-error:stack` |
| `/admin/system/roles/list`、`/roles/save`、`/roles/remove`（后两项同前缀） | 列表 / 新增编辑启停 / 移除未绑定角色 | `role:read / role:write / role:remove` |
| `/admin/system/menus/tree`、`/menus/save`、`/menus/remove`（同前缀） | 全树 / 节点属性 / 移除无关联节点 | `menu:read / menu:write / menu:remove` |
| `/admin/system/roles/grants`、`/admin/system/roles/grant` | `{id}` → 两端开关、菜单、已选及锁定 ID、版本；写入 `{id,ids,userAccess,adminAccess,version,reason}` | `role:read / role:grant` |
| `/admin/system/users/roles`、`/admin/system/users/grant` | `{id}` → 已选角色 ID 和版本；写入 `{id,ids,version,reason}` | `user-role:read / user-role:grant` |

**联调约定（拟）**：登录、注册自动登录和刷新共用 `{token,refreshToken,accessExpiresAt,refreshExpiresAt,user,access}`，到期时间为毫秒时间戳。区分访问过期与已撤销会话；换发成功后不重复请求上下文。仅明确允许重试的查询可自动重放一次，业务写入先核实结果。登录及三类诊断日志分页使用 `{page,size,from,to,...筛选项}` → `{records,total,page,size}`，从第 1 页开始。管理员编辑用户时，JSON 与 multipart 都要保留未提交字段，显式清空另验权限；有角色查看权限的管理员可在用户列表批量取得角色摘要。

角色、菜单及分配接口均需 ADMIN 身份和对应权限。允许配置菜单名称、图标、顺序、显隐及已注册路由绑定；新增一个菜单不会自动新增后端功能。接口到权限码的映射由代码和契约测试维护，不允许在页面中改写接口地址、SQL 或系统保留权限。

示例：只兼任订单客服的会员。旧 `user.role` 仍为 USER，下面是新增的 `access` 部分（用户端菜单从略）。

```json
{
  "roles": ["USER", "ORDER_SUPPORT"],
  "userAccess": 1,
  "adminAccess": 1,
  "home": "/admin/orders",
  "routes": ["AdminOrder"],
  "permissions": ["order:read"],
  "revision": "示例修订号"
}
```

`revision` 只用于发现错过的通知，与授权保存时的并发控制字段 `version` 分开。新库走 `schema.sql` 和启动初始化；本地重建脚本为 `scripts/sql/rebuild.sql`。已建旧库应停服备份，只执行一次 `scripts/sql/upgrade-role-access.sql`，按原有效管理权限回填自定义角色。

## 7. 交易不能被权限重构打断

| 链路 | 必须保持的行为 |
|---|---|
| 平台一步抢购 | `/user/products/purchase` 保留按商品合批、失败拆批、事务完成后返回。重复 requestId 返回原成交，不得与待支付流程重复扣库存。 |
| 平台及闲置预占 | `reserve → PENDING → PAID / CANCELLED / EXPIRED`。每买家、每类型、每目标最多一笔待支付；同请求编号参数必须一致。预扣可售量及适用的积分券，5 分钟内保留。平台先锁商品再锁账号；闲置先锁买卖方再锁挂单。多账号按第 3.3 节的字符串顺序锁定。结束先锁预占记录，等待后重新核对到期时间。 |
| 支付和超时 | Redis Lua 快照只减可售量，数据库做最终校验；缓存 30 秒过期不能释放 5 分钟预占。事务失败或释放后失效快照；Redis 失联时保留数据库兜底。超时扫描、取消、支付只允许一次终态变更。支付成功创建独立订单，通过唯一 payment_id 关联支付；取消/过期只退一次，不能入库或发奖。 |
| 闲置和仓库 | 保留旧 `/market/buy`。只卖自己库存、不能买自己挂单；报价核对价格与 updatedAt。下架只退未预占部分；已预占部分取消或超时且挂单已下架时，按持有人和原入库批次归还，核验订单与来源，不能按同名或 product_id 随意合并。管理员只能转移已入仓且未上架的可用库存，任何挂单均不可转移。 |
| 收益和账务 | 平台实际支付额 × 配置比例奖励买家和有效直邀人（默认 10 和 0.01）。新单限用 0.1 积分的非负整数倍，10 积分抵 1 元；一单一张长期券，可叠加积分，扣完两者须严格 >1000 元。闲置不抵扣，按首次售出金额的 1% 选发积分或券，不能上架即发。 |
| 账户变更 | 退出、强制下线或撤后台角色不能直接改动订单。普通会员仍可重登继续支付；封禁、注销需按现有买卖双方状态规则阻止无效结算，系统释放不依赖登录会话。旧令牌、旧版本页面与新会话都不能重复成交。注销释放手机号和邀请码，原账号留在历史关联中；旧单过期只恢复原账号资产，不按重用的手机号查人。 |

继续模拟收款。微信、支付宝的真实支付、回调、补单、退款不在这次重构范围，不把预占记录解释为真实到账凭证。详细原合同见 [支付说明](../server/PAYMENTS.md)；Redis 开关以运行时 YML 和环境变量为准。

### 7.1 待支付、可售量和交易结果分别判断

| 情况 | 判定依据和动作 |
|---|---|
| 提交预占后断网 | 使用原 requestId 查询本人预占，以原单核对类型、目标、数量及金额；绝不按同名商品匹配。查无记录也可能是事务未提交，显示“结果待确认”。用户明确重试且原编号和原参数完整时才可用原请求重试。丢失编号时只列本人待支付及已成交订单供选择，不拼造请求。 |
| 支付、取消响应丢失 | 用支付记录 id 查询本人单条记录。PAID 按 payment_id 查成交并返回独立 orderId，CANCELLED 与 EXPIRED 分别展示取消、到期；PENDING 只表示查询时尚无终态。超时、查无结果不能推断未付款，不自动重发 pay、cancel 或重新下单。 |
| 到期和扫描不同步 | [支付查询](../server/src/main/resources/mapper/PaymentRepository.xml) 按 PENDING 查，扫描每轮最多 200 笔。因此截止时间已到仍可能查到该行。页面禁付、显示“到期处理中”，定时重查；只有释放事务成功才恢复可售量、积分和券。支付与取消竞争按锁定后服务端时间及已存状态判定。 |
| 下架、售罄与预占并存 | 平台下架停止新购，已预占按锁定价格结算，不能删除；闲置下架只归还可售部分，剩余挂单保留到最后一笔终态。取消时仍在线则退回可售，否则退回原批次。公开详情查不到不能阻断本人继续付款。 |
| 商品删除（已确认） | 锁定商品后检查全部版本的库存记录和未释放预占，任一存在则拒绝。无库存且只有取消或已释放超时记录时允许逻辑删除。按[数据库方案第 2 节](SnapBuy数据库重构设计.md)保留版本、明细、支付与原图；从管理列表、大厅、详情、商品计数和新购入口移除，禁止重新上架。 |
| 账号状态变化 | 旧一步闲置、新预占、付款统一按成交时有效买卖双方校验，列表和详情不推荐不可交易卖家。卖家失效时阻止成交，买家可取消；买家无法登录仍由到期任务释放。封禁、注销不能跳过归还或伪造成交。 |
| 抵扣、奖励与通知 | 平台下单锁定金额和抵扣，支付不二次扣款；按成交时的奖励配置和有效邀请人计奖。无券全积分抵完也必须等 PAID，实付为零则无正额消费奖励。重复终态只读结果，不再发送购买、售出或首奖通知。 |

**查单（已确认，待实施）**：现有 pending 只查待付、订单列表只查已成交，无法区分取消和过期。新增 `POST /api/user/payments/status`，按当前用户 ID 与支付 ID 或原请求号联合查询，扩展 [Payment 返回结构](../server/src/main/java/com/snapbuy/service/PaymentService.java)。id 始终是支付号；PAID 通过唯一关联返回字符串 orderId，其他状态为 null。支付、取消、待付和查单响应保持一致。两项均传或均空拒绝；非本人和不存在统一返回未找到。只查已提交的预占记录，旧一步交易仍查原成交记录。单次查单归 QUERY，返回已落库的四种状态之一；“结果待确认”“到期处理中”只是界面提示，不新增库状态。查单不申请行锁、不改 Redis 和资产，不重复发送消息。

**释放任务**：[当前扫描](../server/src/main/resources/mapper/PaymentRepository.xml) 每轮都从最早 200 条开始，若这 200 条持续回滚，后续正常单会一直排不到。建议固定本轮截止时间，按 `(expires_at,id)` 向后分批扫描，失败也推进游标；到末尾再回首批重试。每笔独立事务，失败保留待处理状态并告警，重启可从头扫，重复处理依赖原终态条件更新。不能跳过失败单的对账或把扫描完成当成全部已释放。

**请求重试（已确认）**：[现有预占](../server/src/main/java/com/snapbuy/service/impl/PaymentServiceImpl.java) 未保留闲置首次报价版本。新库将首次校验通过的 expectedUpdatedAt 存入 trade_details.expected_updated_at，精确到微秒。先按本人和 requestId 核对入口、类型、目标、数量、单价、积分、券及闲置原版本；未传积分视为 0。原参重试返回已提交的原记录及其当前状态，不拿挂单最新时间比较；异参、跨入口拒绝。原单查询优先于 Redis 售罄判断，唯一键竞争回滚后按同一规则复查。仅新请求锁内核对当前报价和库存。预占必须报价；[旧平台一步](../server/src/main/java/com/snapbuy/service/impl/ProductServiceImpl.java) 未传报价仍按原合同处理，传了就与锁定单价核对，缺省数量为 1。[旧闲置一步](../server/src/main/java/com/snapbuy/controller/MarketController.java) 只传挂单 ID、版本和数量，按锁内同版本的售价成交，没有 requestId，禁止自动重发或用作预占失败兜底。

**可售量同步**：实时查询读取已提交的可售量。预占已扣减，付款不重复扣；取消或到期按目标和挂单状态归还。一步成交、后台调整、上下架、删除、释放或事务失败后按类型和目标失效对应快照。Redis 过期或滞后的零库存不得直接否决原单或新购，回查数据库；快照有余量也不能跳过数据库条件扣减。

### 7.2 入库批次与首售奖励：两个独立判断（业务规则已确认）

**下架看入库批次，发奖看卖家取得这件货的订单。** 一个订单能拆成多个批次，一个批次也能拆成多条库存行。库存行 ID 只定位操作对象；商品 ID、时间、昵称都不能代替批次。入库归属集中在 inventory_batches，首奖关联在 inventory_orders，未执行 DDL。

| 事件 | 订单号 order_id | 建议的入库批次 batch_id | 奖励处理 |
|---|---|---|---|
| 平台成交入库 | 新平台订单 | 新批次 | 新订单尚未获首奖 |
| 拆分上架、下架、预占、取消或到期 | 不变 | 继承原批次和入库时间；上架时间另记 | 均不触发奖励，不重置资格 |
| 管理员部分或整批转移可用库存，含转回 | 转入和剩余均沿用原订单 | 每次转入新批次、来源 TRANSFER、重记入库时间；转出剩余批次不变 | 所有转入批次共享原订单资格，转移本身不发奖 |
| A 卖给 B，随后 B 卖给 C | A 卖出时以 A 的取得订单判奖；B 取得新的闲置成交订单，之后以 B 的订单判奖 | B、C 各自新建订单、批次和在库行，不复用卖家的挂单行 | A 若符合条件获一次；B 新订单不继承 A 的已奖标记和奖励类型，B 再卖时可独立获一次 |

- **转移前置条件（已确认）**：[现有转移实现](../server/src/main/java/com/snapbuy/service/impl/WarehouseServiceImpl.java) 只挡已移除和有预占的库存，整行换持有人或部分复制时会保留上架状态。目标为锁定后复核持有人、可用数量、`OWNED` 且无待支付。[平台入库](../server/src/main/resources/mapper/PurchaseBatchMapper.xml) 允许 `OWNED + online=true`，不能单看 online 判定上架。`LISTED` 无论有无预占、线上或下架待结算、全部或部分转移均拒绝，不自动下架。下架真正退回的可用行才可转移，不影响同批其他可用行。失败不改变持有人、挂单、奖励或库存，不发送成功通知；转移与上架竞争时后取得锁者按最新状态校验。
- **归还**：[当前查询](../server/src/main/java/com/snapbuy/repository/InventoryRepository.java) 按持有人、订单、来源查第一行，同单多次转入仍有歧义。新库从挂单读取 batch_id，再按 batch_id 和 listed_at IS NULL 唯一定位原行，不按时间、状态或用户猜归属。全量和部分上架均新建挂单；保留原在库行，零数量时隐藏。锁定并核验归属和订单后只退回同批次原行。若管理员已清零或移除原行，仅恢复本次合法归还量及 OWNED 状态，不复活已移除的数量。原行缺失或冲突时停止并对账。后台强制下架、取消和超时共用归还逻辑。[库存服务](../server/src/main/java/com/snapbuy/service/impl/WarehouseServiceImpl.java) 的拆分、整行过户和复制分支都要覆盖。
- **首奖**：[当前首奖逻辑](../server/src/main/java/com/snapbuy/service/impl/ListingRewardServiceImpl.java) 按持有人和订单查库存标记，过户还会将已奖标记带给买家。建议在 `inventory_orders` 以取得订单为唯一判断点，仅存 first_reward_order_id 指向首次获奖成交，通过原挂单及批次取实际获奖人和类型，listingRewardGranted 由该关联派生。旧一步成交和新预占付款都先保留卖家原订单号，再为买家独立入库；同一原订单不同持有人并发卖出时，事务内条件更新未发奖状态，只有更新成功者入账并收到首奖提示。失败回滚资格、资产与消息；其他合法成交正常入库，只发送普通通知。禁止依赖可能被复用、移除或转移的库存行作为唯一发奖凭据。
- **金额**：按首次符合条件的实际成交数量 × 成交单价 × 1%，四舍五入到分；券按该面额，积分按该金额乘当时的奖励比例。例：首次售出 2 件、每件 100 元，按默认比例发 20 积分或 2 元券；剩余部分再卖不补发。沿用现行未选类型或奖励金额舍入为零时不发奖、不占用资格的处理，不显示“已发放”。
- **初始化与回退**：从新库第一笔交易起写入批次与首奖资格。旧样本只用于回归，不按商品或时间猜批次，不根据旧标记补发。切换后不得回退到不维护批次和首奖状态的版本。

### 7.3 结算、查询与统计的一致性

- **积分精度（已确认）**：[旧抵扣逻辑](../server/src/main/java/com/snapbuy/service/impl/PointsServiceImpl.java) 允许 0.01 积分，折为 0.001 元后舍入到 0 元，仍扣积分。新平台预占与旧一步新购共用校验：0 或未传表示不用，正数须为 0.1 的整数倍且不超过余额，非法输入直接拒绝，不擅自截断。每 0.1 分抵 0.01 元，余额、奖励和流水仍保留两位小数。未成交释放原扣值，历史已锁定预占按原报价结算或原数退还，同号重查与回执不按新规则重算。闲置不抵扣。
- **结算配置**：[合批与预占结算](../server/src/main/java/com/snapbuy/service/impl/PurchaseTransactionImpl.java) 在读已提交隔离级别分两次取买家和邀请比例。若设置变更恰在两次查询之间提交，可能拼出从未配置过的比例组合。建议每次结算事务用一次查询取得整组参数，合批共用，实际支付时计奖；已经成交的重试读原结果，不按新配置重算。[配置更新](../server/src/main/java/com/snapbuy/service/impl/ConfigServiceImpl.java) 当前没有写管理操作记录，迁移时将修改人、变更前后业务值与更新同事务提交，失败一起回滚。
- **按日筛选**：[仓库页面](../web/src/views/user/warehouse/index.vue) 传结束日 23:59:59，[库存查询](../server/src/main/resources/mapper/InventoryRepository.xml) 用小于等于，[入库时间](../server/src/main/resources/schema.sql) 精度为微秒。目标为业务日期起点含、结束日次日零点不含。为保持旧接口精确时间上界语义，仓库按日查询可传 `23:59:59.999999`，仍用 `<=`；商品和闲置保留现有 23:00 加一小时再用 `<` 的转换，不能再多加一天。跨月、跨年、单边时间与分页总数一起核对。
- **注册总量（已确认）**：[注销](../server/src/main/java/com/snapbuy/service/impl/UserServiceImpl.java) 同时置 deleted 和 banned，而[当前概览](../server/src/main/java/com/snapbuy/service/impl/DashboardServiceImpl.java) 按 banned 直接计数。概览卡片和圆图都统计全部注册账号，按账号 ID 计一次，不按角色关联行数。按 user_accounts.status 分为正常、封禁、已注销；旧样本先判 deleted 再判 banned。现有 dashboard 与 charts 两个响应分别在根对象及 userComposition 增加 `deletedUsers`；`users = totalUsers = activeUsers + bannedUsers + deletedUsers`（同一数据时点）。历史实付、销量和排行金额不随注销抹除；联系信息不返回内部注销占位值。
- **库存记录**：概览按未移除且排除零数量原在库行的记录数统计，拆出一条挂单可能增加一条记录，不代表多了一件实物。库存对账按件数计算，预占已经从可售量里扣除，尚未释放的到期记录仍占用数量，不能同时计入可用。

### 7.4 业务查询和运营概览性能

**两端订单同时切换（已确认）**：保留 POST /api/user/orders 和 /api/admin/orders 两个路径，请求体传 page（从 1 开始）、size（5、10、20、50）；缺省第 1 页、5 条，非法值拒绝。返回 data 为 `{items,page,size,totalElements,totalPages}`，行仍含原详情，空页返回空 items 和准确总数。移除全量数组模式，无分页参数也不得返回全量。个人从登录上下文限定 buyer_id，可用字符串 orderId 精确定位本人已付订单；后台仍保留订单号包含匹配、订单类型、商品名称和卖家昵称四项筛选。按 created_at DESC、id DESC 排序，筛选与精确计数在数据库执行，禁止加载全部账号或订单到 Java。前端、curl 示例、冒烟脚本及服务测试同批切换。

每次打开或刷新概览读取主库最新已提交数据，禁止跨请求复用旧统计。卡片和图表分别以短只读事务执行，不能在成交事务中跑报表。采用[数据库设计](SnapBuy数据库重构设计.md)第 7、8 节的聚合查询和索引验证；禁止全量读取用户和商品实体到 Java 做统计。全期实付及排行、七天销量只按成交订单统计，付款预占、库存转移、角色和挂单不能放大金额。累计实付与前十读 buyer_spending，七天趋势仍查成交订单和明细。统计 SQL 不再遍历所有历史订单；只在对账或停用汇总时回查全期订单。

同机 MySQL 8 常规负载下，常用分页和详情、卡片、图表的 P95 分别不超过 **200 / 300 / 500 毫秒**，且不慢于逐项基线。原数组查询、实时轮询、交易和登录也逐项比较。按[回归清单](SnapBuy接口权限与回归清单.md)第 4 节执行，首轮直接抢购与预热后 5000 人分别验收。

## 8. 从启动到 YML 生效

### 8.1 参考框架的加载链

以下按本机 SpringBlade 源码、资源文件和 `cp.txt` 指向的 5.1.0 组件静态核对；Java 路径相对第 1 节目录，资源相对 `src/main/resources/`。没有启动参考服务。区分“配置写了什么”“谁读取它”和“运行后是否生效”。

1. `Application.java` 开启调度并调用 `BladeApplication.run`。在 `blade-core-launch` 中，`BladeApplication.createSpringApplicationBuilder` 处理 dev/test/prod，设置 `spring.profiles.active` 与 `blade.env`，并发现 `LauncherService`。本仓库 `META-INF/services/org.springblade.core.launch.service.LauncherService` 注册的 `common/launch/LauncherServiceImpl` 设置 Sentinel 控制台地址；不能据此认定已部署限流服务。根目录 `Dockerfile` 的默认参数选择 test，部署入口也会影响结果。
2. `application.yml` 集中声明 Tomcat 线程、任务池、上传、静态资源、日志、MyBatis-Plus、报表、接口文档、存储、认证、JSON 视图、请求过滤及租户；`application-{dev,test,prod}.yml` 按环境重写数据源、Redis、社交接入和上传属性等。`logging.config` 通过 `classpath:log/logback_${blade.env}.xml` 选文件。`blade.env` 属于此启动链，普通 Spring Boot 项目不能只复制这行。
3. `common/config/BladeConfiguration` 注册路径与资源规则；`SwaggerConfiguration` 按认证、系统、工作台分组；`BladeReportConfiguration` 组装报表数据源。后两者使用条件属性并设 `matchIfMissing=true`。SnapBuy 可选集成需要明确启用条件，避免缺配置时意外开启。现有 Spring Boot 入口和调度足够，不新增 Launcher SPI。

### 8.2 SnapBuy 现状和目标文件

现在只有 [公共 YML](../server/src/main/resources/application.yml) 和 [MySQL 覆盖文件](../server/src/main/resources/application-mysql.yml)。公共配置默认 H2 文件库、SQL 初始化 always、H2 控制台启用、短信 local、Redis 预扣启用；切 mysql 只替换数据源。测试另有 [短信覆盖](../server/src/test/resources/application.properties)。`SecurityConfig` 的跨域来源目前是本机 5173，`AdminAccess` 读取 `app.admin-allowed-ip`，其余多处通过 `@Value` 取值。目标如下：

| 文件（目标） | 职责 | 约束 |
|---|---|---|
| `application.yml` | 端口、上传、Mapper、超时、日志策略、环境变量映射等共同项 | 不指定生产凭据和本地测试身份；公共默认关闭控制台及自动执行 DDL。 |
| `application-local.yml` | 本机开发、测试短信、开发跨域、可选示例数据 | 固定码只在显式测试模式读取；仅本地 H2 可按需开启控制台和建表。 |
| `application-test.yml` | 独立测试库、单独 Redis 前缀、文件及日志目录、模拟短信 | 自动化默认用临时 H2；压测选择独立 MySQL 8。测试资源移入 test 范围，避免遮住生产校验测试。 |
| `application-prod.yml` | 明确允许的来源、持久目录、真实短信、运行日志与生产校验 | 禁 H2、固定码、演示商品和自动建表；必须已执行并验证迁移。无阿里云配置时使用 local/test 预览。 |
| `application-h2.yml` / `application-mysql.yml` | 仅管理连接、驱动、方言、连接池 | 保留文件库位置及原连接变量。数据库文件不控制短信、权限、日志级别或示例数据。 |
| `logback-spring.xml` | 一个文件用 `springProfile` 区分输出端，`springProperty` 读取目录等 | 日志目录与上传、静态资源、构建产物分开。 |

**启动规则**：新启动命令显式选一组环境与一个数据库，如 `local,h2`、`local,mysql`、`test,h2`、`test,mysql`、`prod,mysql`。按公共 → 环境 → 数据库组织配置，避免不同层争写同一键。部署允许环境变量覆盖；命令行仅传非敏感参数，最终组合必须再校验。保留旧的无 profile 本地入口和 `mysql` 单独启动入口：过渡期由本地启动配置补齐为 `local,h2` 或 `local,mysql`，需打印兼容提示；生产启动入口必须显式声明 `prod,mysql`，不得回落本地。多环境、多数据库、生产选 H2、生产开启 local 短信均在连库写数据前拒绝。兼容入口只面向本机，验收要覆盖 IDE、脚本与打包 JAR。

### 8.3 配置绑定与失败策略

沿用 `security/SmsProperties` 的 `@ConfigurationProperties`、`@Validated` 及跨字段校验方式。业务服务注入类型化配置，不在多个类重复给同一字段设默认值。下表是迁移约束，先保持旧键可用，逐组迁移并对比有效值；敏感配置对象禁用明文 `toString`。

| 边界 | 保留或新增配置 | 校验、降级与归属 |
|---|---|---|
| 账号、会话、加密 | `snapbuy.data-key / jwt-secret / token-hours / admin.*`，增加刷新期；兼容 `app.admin-allowed-ip` | 资料密钥 Base64 解码必须 32 字节，沿用原密钥；认证材料独立，过期值为正。已有库不因启动参数重建管理员。网络限制按第 5 节执行整账号准入。 |
| 短信 | `snapbuy.sms.*`，保留 `SNAPBUY_VERIFICATION_CODE`、`ALIBABA_CLOUD_ACCESS_KEY_ID / ALIBABA_CLOUD_ACCESS_KEY_SECRET` 及签名、模板环境变量 | local 与 aliyun 按模式互斥校验；阿里云 SendSms 缺配置不启动，不静默降为固定码。保留 6 位、300 秒、60 秒、5 次、单机每分钟总发送上限和重启失效。 |
| 雪花节点 | 建议 `snapbuy.id.datacenter-id` 和 `snapbuy.id.worker-id` 按部署注入 | 各 0–31。仅隔离本地单实例可使用约定专属节点。共享环境缺失、重复、越界或无法确认节点安全时禁止发号，见第 3.3 节。 |
| 数据库、Redis | 兼容 `SPRING_DATASOURCE_*` 与 mysql 的 `DB_HOST / DB_PORT / DB_NAME / DB_USER / DB_PASSWORD`；`spring.data.redis.*` 管连接、`snapbuy.redis.*` 管预扣开关和前缀 | 连接配置冲突明确报错；数据库不可用不接单。Redis 保留 500ms 超时、5 秒降级和 30 秒快照语义；前缀按环境隔离，切换前处理旧快照。 |
| 图片、跨域 | `snapbuy.upload-dir`、`spring.servlet.multipart.*`、拟新增 `snapbuy.web.allowed-origins` | 启动检查持久目录；单文件 10MB、总请求 31MB，应用与容器校验一致。分环境允许来源，保留 POST、Authorization 和 Content-Type。 |
| 经营规则、交易时间 | `business_config` 仍由 `ConfigServiceImpl` 维护 `purchasePointsPerYuan / invitePointsPerYuan / couponAmount` | 后台修改生效且可审计，YML 不再存第二份。5 分钟预占按照记录自身的 `expires_at` 判定，历史交易禁止按新参数重算。 |

下面是**拟新增的公共配置片段**，仅展示覆盖关系与单位。普通查询采样率、慢阈值、单批数量是压测起点。保留天数只适用于三张新日志表。

```yaml
spring:
  sql:
    init:
      mode: never
  h2:
    console:
      enabled: false
  servlet:
    multipart:
      max-file-size: 10MB
      max-request-size: 31MB
snapbuy:
  data-key: "${SNAPBUY_DATA_KEY}"
  jwt-secret: "${SNAPBUY_JWT_SECRET}"
  id:
    datacenter-id: "${SNAPBUY_ID_DATACENTER_ID}"
    worker-id: "${SNAPBUY_ID_WORKER_ID}"
  redis:
    enabled: ${SNAPBUY_REDIS_ENABLED:true}
    prefix: "${SNAPBUY_REDIS_PREFIX}"
  log:
    slow-threshold: 1s
    query-sample-rate: 0.01
    retention-days:
      api: 7
      business: 90
      error: 30
    cleanup-batch-size: 500
```

各环境提供独立的 Redis 前缀默认值或显式注入，集成测试用独立临时密钥。采样率须在 0 到 1 之间，阈值、保留天数和批量必须为正，非法值拒绝启动，不能解释为立即清空。启动摘要只显示环境、数据库类型、短信模式、Redis 开关、日志策略和迁移版本，不打印配置对象、连接串或凭据。

## 9. 日志打印、入库和后台排查

### 9.1 SpringBlade 实际提供了什么

| 证据 | 静态核对结果 | SnapBuy 取舍 |
|---|---|---|
| `log/logback_dev.xml`、`logback_test.xml`、`logback_prod.xml` | 开发控制台 root INFO、项目 DEBUG；控制台格式含毫秒、级别、PID、线程、logger 和异常。test 与 prod 文件内容相同，控制台外有 INFO、ERROR 两个精确级别过滤器，WARN 不进这两个文件。 | 采用分环境输出，明确覆盖 WARN。参考文件按日命名、历史 365 天，另写了 500MB 触发策略，未实测其组合滚动效果。文件保留不能当成数据库保留期。 |
| `core/log/config/BladeLogToolAutoConfiguration.java`、`core/log/event/*LogListener.java` | Web 配置注册 `ApiLogAspect`、`BladeLogger` 和三类监听器。监听器标注 `@Async / @Order / @EventListener`，补服务与环境信息后交给 `modules/system/service/impl/LogServiceImpl` 分别保存。 | 借鉴分流，另验异步线程和失败行为。不要把监听注解当成持久化保证。 |
| `blade-starter-log` 5.1.0 中 `ApiLogAspect.around`、`ApiLogPublisher`、`BladeRestExceptionTranslator`、`BladeLogProperties` | 切点是 `@annotation(apiLog)`，正常返回后发布事件；异常翻译器另有错误事件。配置前缀为 `blade.log`，含 api/error/usual。仓库业务 Java 未检出 `@ApiLog` 标注，环境文件的 `blade.prop.log-mode` 不能作为全接口入库的证据。 | 采用统一请求完成钩子覆盖成功、失败和异步结果，业务事件由具体服务发出，避免遗漏未加注解的写请求。 |
| `doc/sql/blade.mysql.all.create.sql:162,194,229`、`modules/system/controller/Log{Api,Usual,Error}Controller`、`wrapper/LogErrorWrapper` | 三表 `blade_log_api / blade_log_usual / blade_log_error` 有分页、详情入口。`LogAbstractUtil` 可采集请求参数；错误详情包装器处理参数、堆栈和消息。`CaptchaTokenGranter` 有占位符打印账号与 IP 的例子。 | 采用参数化打印、列表和详情分离。只收白名单字段，写文件和入队前已脱敏，不能等到后台展示才处理。 |

### 9.2 开发人员怎么打日志

当前 `RedisStockGate` 用 WARN 提示降级，`ImageStorageServiceImpl` 在缩略图失败、资料图清理失败时输出 WARN，`PaymentServiceImpl` 在到期释放失败时输出 ERROR。`GlobalExceptionHandler` 已处理业务、校验和上传大小错误。新增统一日志入口后，保留这些业务语义，避免控制器、服务、全局异常处理重复打印同一异常。

| 级别 | 打印时机 | 例子 |
|---|---|---|
| DEBUG | 开发定位；生产默认关闭 | 一次批处理的排队与 SQL 阶段耗时，不输出 SQL 实参。 |
| INFO | 启动、降级恢复、任务与交易批次摘要 | 一批共多少笔、成功/售罄/拆批各多少、耗时多少。常规售罄不逐笔打堆栈。 |
| WARN | 可恢复异常、慢调用、明确的拒绝或重试信号 | Redis 首次降级、缩略图回退；重复告警按事件聚合并报告次数。文件限频不影响接口日志必记规则。 |
| ERROR | 未预期异常，或需要后续修复的任务失败 | 到期释放失败带支付记录号和重试状态；同一异常在负责处理的边界只打印一次脱敏堆栈。 |

使用现有 SLF4J，类级 `private static final Logger`，消息固定、变量用 `{}`，不拼接字符串。固定字段：带时区毫秒时间、级别、服务、环境、线程、logger、`traceId`、事件名。按需加路由模板、结果码、耗时、业务单号、批次号；诊断输出没有用户上下文时标记 system 或 anonymous。示例：

```java
log.info("event=purchase.batch batchId={} count={} succeeded={} soldOut={} costMs={}",
        batchId, count, succeeded, soldOut, costMs);
log.warn("event=stock.redis.fallback retryAfterMs={} cause={}", retryAfterMs, causeType);
log.error("event=payment.expire.failed reservationId={} retry={} errorType={}",
        reservationId, true, errorType, sanitizedException);
```

- `sanitizedException` 表示已裁剪、已清理消息和原因链的异常，置于最后，避免驱动或供应商异常带出参数。不能简单记录 `ex.getMessage()`、整个 DTO、请求头、请求体、返回体、SQL 实参、上传文件、原始文件名、验证码、密码、Token、Cookie、密钥、支付码、联系方式或身份证银行卡。只用服务生成的内部编号；自由文本移除控制字符、限长。登录审计允许掩码账号与受限来源信息。原操作记录仅保留业务需要的摘要和原因，禁止复制到诊断日志。
- local 以控制台为主；test/prod 控制台和持久文件。建议 `app` 文件收 INFO/WARN，`error` 文件收 ERROR，使用 `SizeAndTimeBasedRollingPolicy`、`%d{yyyy-MM-dd}` 与 `%i`，显式限制单卷、历史天数和总容量。建议从每卷 100MB、每类 7 天且各 2GB 开始；实测跨日、同日多卷、磁盘不足、容器重建和 WARN 可检索。与下表的数据库生命周期分开。

### 9.3 分表与写入时机

| 表 | 谁写、何时写 | 读者和保留策略 |
|---|---|---|
| `admin_operations`（已有） | `OperationLogServiceImpl` 保留操作者 ID、昵称快照、目标类型和目标 ID、动作、详情和旧记录解析。管理写入与审计同事务，授权、强制下线也写；审计失败则不提交变更。 | 原操作记录页 `audit:read`，不受诊断清理影响。 |
| `auth_login_log`（第 4 节） | 成功与会话变更同事务；失败在回滚后用独立事务记录。强制下线事件指向被下线账号，操作者另见管理审计。 | `login-log:read`，独立于三类清理。 |
| `sys_log_api`（新增） | 每次命中规则的请求完成时记一次：`route, operation, http_status, result_code, cost_ms, record_reason`。索引 `(route,created_at,id)`。 | 接口日志，7 天。 |
| `sys_log_business`（新增） | 提交成功后记关键状态变化：`module, action, target_type, target_no, from_state, to_state, batch_id`。索引 `(target_type,target_no,created_at)`。 | 业务日志，90 天。 |
| `sys_log_error`（新增） | 未预期异常在处理边界记录：`source, error_type, error_code, location, safe_summary, stack_excerpt`。索引 `(error_type,created_at,id)`。 | 异常日志，30 天。 |

三表均适用第 3.5 节，事件字段包括：`id` 主键、`event_id` 唯一、`trace_id`、`actor_id` 可空、`environment`、`created_at`（UTC 事件时间），索引 `(created_at,id)`、`(trace_id)`。重试复用同一 event_id；同个追踪号可有多条业务事件。内部目标 ID 用 `VARCHAR(19)`，与对应业务记录一致。列表不读长字段。不加级联删除，用户注销后仍能排查历史。诊断日志不替代订单、预占、流水、登录日志或管理审计。

**接口采集优先级**（每次请求至多一条接口日志）：

1. 失败或慢请求优先全记，包括认证拒绝、校验错误、413、上传/读图失败、轮询超时、HTTP 错误及响应 `code != 0`。慢指总耗时 ≥ 阈值。二进制成功不要求有业务码。预期业务拒绝不写异常表。
2. 再按服务端路由和处理方法标记 WRITE / QUERY / POLL / IMAGE_READ。所有写操作全记，包括登录、短信发送、标记已读、上传、预占、支付、取消及幂等重放。不能用 POST、URL 后缀或客户端标记推断。新增映射缺少分类时构建检查失败。
3. 正常高频读和图片读取不入库。对同时用于详情与轮询的相同请求，后端无法判断用户意图，按该处理方法整体归入高频读，保留失败和慢请求。其余成功查询按配置采样。日志查询本身也是查询，不通过读日志服务重复发布写日志事件。

**实现链路**：`core` 只定义追踪上下文、采集器契约和不可变事件，`modules/log` 实现批量写入和查询。Service 仍为接口，实现放 `impl`。业务模块不注入日志 Mapper，日志模块不回调订单、用户等业务服务。

- 进入安全过滤器前生成服务端 `traceId`，放到请求属性与 MDC；认证后补内部主体。记录开始时间用单调时钟。可用响应头 `X-Trace-Id` 返回排查号，不接收业务参数。同步结束或异步完成、出错、超时后通过同一单次结束标记计算总耗时。安全拒绝和全局异常都写入同一结果上下文，不能在 Controller 返回 Future 就结束计时。线程退出在 finally 清理或恢复 MDC。
- `PurchaseServiceImpl` 按商品排队，每批当前最多 2048 笔。队列项显式保存各自追踪号；消费者创建 `batchId`，不继承首个买家的身份。事务提交成功再发布逐笔业务事件；拆批回滚不发布成功，重复请求只多一条接口记录。到期扫描每轮有任务号，每笔带预占号，无用户的系统任务不伪造 HTTP 请求。
- 预占成功记 `PENDING`，支付记 `PENDING → PAID`，取消/过期分别记相应终态。闲置首奖、转移、上下架、发券和积分调整按已提交动作记录。**例**：用户支付成功后因网络中断重试，两次请求各有接口记录，按支付号只查到一次支付成功事件、一次入库。若释放任务失败，异常可查，重试成功前不出现释放成功事件。
- 诊断日志独立有界队列、独立执行器、独立短事务，按条数或时间批写；限制并发，不能挤占抢购任务池和连接池。队列压力高时先舍弃采样候选。必记事件不静默丢弃，批写失败或队列已满时写入独立持久补写文件，按 event_id 恢复去重。告警汇总积压、最老延迟、失败和补写数。写日志自身失败只走应急输出，禁止递归入队。正常停机停止接收后排空；内存队列遭进程强杀或磁盘与库同时不可写仍有丢失窗口，不能承诺故障下零丢失。诊断失败不改变成交结果，关键事实以业务库为准。

### 9.4 后台查询和清理

管理端「日志管理」下设接口、业务、异常三页；与登录日志、原操作记录各有权限。第 6 节新增六个 POST 方法，一类对应一组 page/detail；列表请求体按时间半开区间、追踪号、操作者和类别特有字段筛选，按 `created_at DESC,id DESC` 稳定分页。建议默认近 24 小时、每页 20、最多 100 条。详情按本表 ID 查询，列表和详情均校验同一类读权限；异常堆栈摘要另需动作权限。默认只给 ADMIN，授予客服业务日志读取不会同时开放异常信息或用户资料。跨日志跳转需重新鉴权，不开放任意 SQL、原始载荷、修改或清空入口。

- **排查流程**：拿到订单号 → 业务日志查状态和 traceId → 接口日志查对应结果与耗时 → 必要时按 traceId 看异常或文件。超过 7 天接口日志可能已清理，不能把“查无接口记录”视为没有发生交易。
- **清理流程**：低峰单执行者，固定本轮 UTC 截止时间，只清理三张明确列出的表。按各表保留期选取 `created_at < cutoff` 的最早一批 ID，按 ID 和时间条件复核后短事务删除，批间让出连接，支持暂停、失败续跑和每轮上限。补写前同样检查期限，过期事件不重新入库。补写文件限制权限和容量、按类分开、成功确认或到期后清理。清理任务只输出文件摘要，测试先核对候选数量和边界，不清理登录、审计、订单等其他数据。

## 10. 其他框架设计如何落到业务里

| SpringBlade 入口与机制 | SnapBuy 采用的规则 | 明确不照搬的部分 |
|---|---|---|
| `templates/api/*.vm`、`templates/sql/menu.sql.vm`、`modules/develop` 生成分层代码和菜单 | 每个新增动作同一变更提供 DTO 校验、Service 接口/实现、Mapper、权限绑定、菜单种子、curl 与回归。控制器返回业务结果，由 Advice 封装。 | 模板含 GET、RequestParam、实体入参和手写 `R.data`，不能直接生成本项目接口。不引入在线代码生成和数据源管理。 |
| `application.yml` 的 MyBatis-Plus 全局策略，`pom.xml` 额外打包 Java 目录 XML | 保留现有 resources/mapper 下的 XML、字段级 ALWAYS 更新、加密映射。分页只接收白名单排序字段；同值用 ID 排序。打包后验证每个 XML 的 statement 可加载。 | 按第 3.3 节改造发号，不能只改全局配置。不全局启用 not_null；按第 3.5 节统一处理逻辑删除，不用删除标志代替业务状态。 |
| `modules/desk/controller/NoticeController` 的 `@BladeView`，`blade.jackson.view` 和 `UserWrapper` | 明确列表、详情、本人、后台 VO；按实际字段权限裁剪，批量填充卖家、邀请人、角色显示名。`null`、空串、金额、雪花 ID 字符串 都用契约样例校验。 | 不全局启用 null 转空值、大数转字符串；多角色不能只按一个角色名称选视图。 |
| `common/cache/{SysCache,UserCache,DictCache}`、`RoleServiceImpl.grant`、`config/ehcache.xml` | 借鉴按域划分缓存。首版从数据库验证会话与有效授权，请求内复用结果；授权变更提交后更新版本。库存 Redis 只是加速，短信仍是单机内存。 | 不复制静态获取 Bean 和清空整个缓存域；有 Ehcache 配置文件不代表所有缓存都由它提供。首版无额外缓存依赖。 |
| `common/config/BladeConfiguration`、`blade.secure / xss / tenant`、`RoleScope` | 一份公开入口清单，过滤器认证、方法权限、服务内归属、VO 字段裁剪四层分工；普通文本按字段校验。前后端联调以第 6 节及清单为准。 | 不放开整个认证前缀；不统一改写密码、验证码或文件内容。不引入租户、部门、数据范围 SQL 维护。 |
| `modules/resource/OssEndpoint`、`oss.*` | 文件能力隔离在 resource。公开商品图与受保护资料图分开鉴权；缩略失败回退、原图读取和资料删除各有测试。 | 继续本地持久目录。无需云存储、桶管理或调整现有图片协议。 |
| Tomcat 最大线程 400、`BladeAsync-` 池核心 5/最大 10/队列 25、`@EnableScheduling` | 这是参考配置值。SnapBuy 分开评估 HTTP、合批、到期、日志批写与清理；日志清理不能堵住每秒的支付扫描。压测分别记录排队、连接等待、锁等待、提交和日志滞后。 | 不直接复制线程数，不把通知、库存、余额、首奖的事务改为异步。 |
| `common/config/SwaggerConfiguration`、`BladeReportConfiguration`、`pom.xml`、`src/test/java/org/springblade/test/BladeTest.java` | 按业务维护可执行接口目录；打包验 Mapper、配置与资源，测试独立指定环境。运营概览沿用查询 Mapper，用户分类按第 7.3 节调整。 | 不默认开放文档页，不新增报表引擎、Excel、社交登录或整套 starter。 |

**提交前的工程检查**：业务代码不能反向依赖 Controller；接口层不注入 Mapper；避免同类自调用导致事务边界失效。参数校验在 DTO，状态和跨表规则在 Service，受影响行数与幂等结果显式判断。新的日志、配置和授权代码同样遵守分层约束。异常响应保持原契约，意外错误只回通用提示与可追踪信息。迁包、改行为、调性能分批交付，出现偏差能单独定位。

## 11. 分阶段交付和回退

**工程规范随阶段交付**：P0 冻结配置键、日志样例与性能基线。P1 先完成环境隔离、启动校验、文件日志、追踪号及 14 + 6 + 3 张表的新库初始化脚本。P2 接入会话审计、接口分类、业务事件、异常采集和补写；P3 联调六个查询方法及菜单权限。P4 每迁一个域核对事件与事务。P5 在隔离库演练清理、故障恢复及压测，清理策略经过边界验收后才启用。若诊断模块异常，隔离故障写入、保留待补写事件；回退不删除表，不回退登录校验或管理审计。

| 顺序 | 每次交付 | 放行条件 / 回退 |
|---|---|---|
| P0 现状冻结 | 固定前后端工作区版本，记录 56 路径、三组双格式请求、响应样例、各字段原值分布、数字码对照、旧角色结果、每条查询与交易基线、概览两接口及页面分区可见时间。用脱敏副本或新测试库。 | 现有测试和关键业务能重放，数据对账有基线。未通过先区分存量问题。 |
| P1 新库准备 | 先完成节点准入和统一发号，再创建新库结构、初始化权限与配置，验证所有普通和批量写入路径；前后端同步启用字符串 ID 后才接受真实写入。 | 空库启动、注册、已有账号重启、封禁、注销和重复初始化一致。未通过不接流量。 |
| P2 权限和会话 | 建角色菜单服务、统一权限入口、真实会话及日志；保留旧响应字段，ID 格式按第 3.3 节执行。将所有 `requireAdmin` 和路径规则逐项映射，先以两内置角色验收。 | 完成双角色等价测试、撤销测试和会话切换演练。旧凭证停用后禁止回滚至接受旧凭证的构建。 |
| P3 联调 | 提供菜单树、角色分配、动作及字段授权；前端另行对接。先验证只有订单权限的账号和多角色账号，再开放自定义角色分配。 | 无权功能不展示且后端拒绝；撤权后下一请求生效。失败时关闭新增授权入口，保留当前会话和权限校验，不给自定义人员补 ADMIN。 |
| P4 逐域迁包 | 先资源、通知、配置和统计；再商品、订单读、仓库、权益；最后交易协调、批量 Mapper、定时任务。迁包、第 3.2 节数字码验证与第 7.2 节批次、首奖规则分开交付；后者单独验证新库初始化、并发、交易对账及兼容回退，再接新支付前端。 | 每次验证 Mapper 装载、旧路径对比、相应交易与数据库结果。失败退回上一个兼容当前权限和会话的版本。 |
| P5 收尾 | 真实 MySQL 8 隔离库及 Redis 独立前缀回归并压测，演练新旧版本交接。完成观察后再评估淘汰兼容字段。 | 逐项性能门槛、回归、并发、对账和回退演练全通过才交付。删除列、旧接口下线、生产切换另行确认。 |

**新库启用及切换细则**

- 隔离库验证空库建表、初始化及备份恢复。首个管理员绑定 USER + ADMIN，普通注册绑定 USER，不按固定主键或手机号猜角色。无有效管理员或孤立关联要阻断切换。
- 旧 `role` 仅作兼容投影：只有内置 ADMIN 映射 ADMIN，其他一律 USER。按有效角色关联实时计算，不再写 user_accounts.role；重复初始化不得覆盖已编辑的授权。
- 旧数据不迁入。切换前明确目标环境、库名、备份和清理范围，旧库有未完成预占先停止新单，等结算、取消或到期释放并对账。旧样本、旧缓存和会话不带入新库，不通过启动逻辑删除数据。
- 等旧实例在途批次完成、停止旧任务，再由新实例接管。新库有写入后只能回退到兼容雪花 ID、数字码、支付关联和授权的版本，不用旧快照覆盖新成交，不重新初始化数据。

**建议第一批只交付 P0–P1**。可先评审用户—角色—菜单模型、权限清单和账号初始化行为，再动登录与交易代码。开发完成的判定依据为[逐项回归和性能门槛](SnapBuy接口权限与回归清单.md)，本方案本身不代表重构已通过测试。

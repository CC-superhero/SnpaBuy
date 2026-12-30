-- SnapBuy 本地开发 / 测试专用。请先停服并确认当前选中的数据库。
-- 警告：会永久删除以下表及全部数据，MySQL DDL 不可回滚，禁止在生产库执行。
-- 仅手动运行。日常启动只使用 server/src/main/resources/schema.sql。
-- 先删引用表，再删被引用表，保留外键检查。
drop table if exists buyer_spending;
drop table if exists inventory_items;
drop table if exists inventory_batches;
drop table if exists inventory_orders;
drop table if exists payment_reservations;
drop table if exists trade_details;
drop table if exists products;
drop table if exists product_versions;
drop table if exists sys_log_error;
drop table if exists sys_log_business;
drop table if exists sys_log_api;
drop table if exists sys_role_menu;
drop table if exists sys_menu;
drop table if exists sys_user_role;
drop table if exists sys_role;
drop table if exists auth_login_log;
drop table if exists auth_session;
drop table if exists user_accounts;
drop table if exists points_ledger;
drop table if exists notices;
drop table if exists coupons;
drop table if exists business_config;
drop table if exists admin_operations;

-- 建表结构与 schema.sql 保持一致。
create table if not exists admin_operations (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    operator_id varchar(19) not null,
    target_id varchar(19),
    operator_name varchar(80) not null,
    target_type smallint not null,
    action smallint not null,
    detail varchar(1000) not null
);

create table if not exists business_config (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    config_key varchar(40) primary key,
    config_value varchar(100) not null
);

create table if not exists coupons (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    owner_id varchar(19) not null,
    amount decimal(12,2) not null,
    used boolean not null,
    source smallint not null
);

create table if not exists notices (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    owner_id varchar(19) not null,
    title varchar(120) not null,
    content varchar(1000) not null,
    read_flag boolean not null,
    index idx_notice_owner (owner_id,read_flag)
);

create table if not exists points_ledger (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    owner_id varchar(19) not null,
    change_amount decimal(18,2) not null,
    change_type smallint not null,
    memo varchar(255),
    index idx_points_owner (owner_id)
);

create table if not exists user_accounts (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    phone varchar(32) not null unique,
    password_hash varchar(255) not null,
    nickname varchar(64) not null,
    invite_code varchar(24) not null unique,
    inviter_id varchar(19),
    status smallint not null default 1,
    points decimal(18,2) not null,
    full_name longtext,
    address longtext,
    bank_card longtext,
    wechat_code longtext,
    alipay_code longtext,
    avatar_url longtext,
    id_card longtext,
    index idx_user_inviter (inviter_id),
    index idx_user_nickname (nickname)
);

create table if not exists auth_session (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    user_id varchar(19) not null,
    access_digest varchar(64) not null unique,
    refresh_digest varchar(64) not null unique,
    access_expires_at datetime(6) not null,
    refresh_expires_at datetime(6) not null,
    revoked_at datetime(6),
    revision int not null,
    index idx_session_user (user_id,revoked_at)
);

create table if not exists auth_login_log (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    trace_id varchar(64),
    user_id varchar(19),
    account_mask varchar(40),
    event int not null,
    result int not null,
    reason_code varchar(64),
    ip varchar(64),
    index idx_login_user (user_id,created_at),
    index idx_login_created (created_at,id)
);

create table if not exists sys_role (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    code varchar(64) not null unique,
    name varchar(80) not null,
    builtin boolean not null,
    user_access boolean not null default false,
    admin_access boolean not null default false,
    enabled boolean not null,
    version int not null,
    index idx_role_enabled (is_delete,enabled)
);

create table if not exists sys_user_role (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    user_id varchar(19) not null,
    role_id varchar(19) not null,
    unique(user_id,role_id),
    index idx_role_user (role_id,user_id)
);

create table if not exists sys_menu (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    parent_id varchar(19),
    side int not null,
    kind int not null,
    code varchar(90) not null unique,
    name varchar(80) not null,
    route_key varchar(80),
    menu_alias varchar(80),
    remark varchar(255),
    icon varchar(80),
    sort int not null,
    visible boolean not null,
    enabled boolean not null,
    version int not null,
    index idx_menu_side (side,parent_id,sort)
);

create table if not exists sys_role_menu (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    role_id varchar(19) not null,
    menu_id varchar(19) not null,
    unique(role_id,menu_id),
    index idx_menu_role (menu_id,role_id)
);

create table if not exists sys_log_api (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    event_id varchar(19) not null unique,
    trace_id varchar(64),
    actor_id varchar(19),
    environment varchar(32) not null,
    route varchar(160),
    operation int,
    http_status int,
    result_code int,
    cost_ms int,
    record_reason int,
    index idx_api_created (created_at,id),
    index idx_api_trace (trace_id),
    index idx_api_search (route,created_at,id)
);

create table if not exists sys_log_business (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    event_id varchar(19) not null unique,
    trace_id varchar(64),
    actor_id varchar(19),
    environment varchar(32) not null,
    module int,
    action int,
    target_type int,
    target_no varchar(19),
    from_state int,
    to_state int,
    batch_id varchar(19),
    index idx_business_created (created_at,id),
    index idx_business_trace (trace_id),
    index idx_business_search (target_type,target_no,created_at)
);

create table if not exists sys_log_error (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    event_id varchar(19) not null unique,
    trace_id varchar(64),
    actor_id varchar(19),
    environment varchar(32) not null,
    source int,
    error_type varchar(180),
    error_code varchar(48),
    location varchar(256),
    safe_summary varchar(256),
    stack_excerpt varchar(3000),
    index idx_error_created (created_at,id),
    index idx_error_trace (trace_id),
    index idx_error_search (error_type,created_at,id)
);

create table if not exists product_versions (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    product_id varchar(19) not null,
    name varchar(120) not null,
    image_url varchar(1024),
    description varchar(1000),
    price decimal(12,2) not null,
    unique (product_id,id)
);

create table if not exists products (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    current_version_id varchar(19),
    total_quantity int not null,
    remaining_quantity int not null,
    sale_start_at datetime(6) not null,
    online boolean not null,
    constraint fk_current_version foreign key (id,current_version_id) references product_versions(product_id,id),
    index idx_products_live (is_delete, online, sale_start_at, id)
);

create table if not exists trade_details (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    buyer_id varchar(19) not null,
    request_id varchar(64) not null,
    order_type smallint not null,
    target_id varchar(19) not null,
    expected_updated_at datetime(6),
    product_version_id varchar(19) not null,
    quantity int not null,
    unit_price decimal(12,2) not null,
    points_used decimal(18,2) not null,
    coupon_id varchar(19),
    coupon_discount decimal(12,2) not null,
    active_slot int,
    foreign key (product_version_id) references product_versions(id),
    unique (id,buyer_id,quantity),
    unique (buyer_id,request_id),
    unique (buyer_id,order_type,target_id,active_slot),
    index idx_trade_stock (order_type,target_id,active_slot,is_delete),
    index idx_trade_version (product_version_id,is_delete)
);

create table if not exists payment_reservations (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    trade_id varchar(19) not null unique,
    status smallint not null,
    expires_at datetime(6) not null,
    finished_at datetime(6),
    unique (id,trade_id),
    foreign key (trade_id) references trade_details(id),
    index idx_payment_expiry (status,is_delete,expires_at,id)
);

create table if not exists inventory_orders (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    trade_id varchar(19) not null unique,
    buyer_id varchar(19) not null,
    payment_id varchar(19) unique,
    first_reward_order_id varchar(19) unique,
    quantity int not null check (quantity > 0),
    simulated_paid decimal(12,2) not null,
    foreign key (trade_id,buyer_id,quantity) references trade_details(id,buyer_id,quantity),
    foreign key (payment_id,trade_id) references payment_reservations(id,trade_id),
    foreign key (first_reward_order_id) references inventory_orders(id),
    index idx_order_created (is_delete,created_at,id),
    index idx_order_trend (is_delete,created_at,simulated_paid,quantity),
    index idx_order_buyer_created (buyer_id,is_delete,created_at,id)
);

create table if not exists inventory_batches (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    order_id varchar(19) not null,
    foreign key (order_id) references inventory_orders(id),
    owner_id varchar(19) not null,
    source_type smallint not null,
    initial_order varchar(19) generated always as (case when source_type in (1,2) then order_id end) unique,
    received_at datetime(6) not null,
    unique (id, owner_id, received_at),
    index idx_batch_order (order_id, is_delete)
);

create table if not exists inventory_items (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    id varchar(19) primary key,
    owner_id varchar(19) not null,
    batch_id varchar(19) not null,
    received_at datetime(6) not null default current_timestamp(6),
    listing_price decimal(12,2),
    quantity int not null,
    status smallint not null,
    online boolean not null,
    listing_reward_type smallint,
    listed_at datetime(6),
    constraint fk_stock_batch foreign key (batch_id,owner_id,received_at) references inventory_batches (id,owner_id,received_at),
    index idx_inventory_batch (batch_id,status,is_delete),
    index idx_inventory_owner (owner_id,is_delete,received_at,id),
    original_batch varchar(19) generated always as (case when listed_at is null then batch_id end) unique,
    index idx_inventory_market (status,online,is_delete,listed_at,id)
);

create table if not exists buyer_spending (
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    created_at datetime(6) not null default current_timestamp(6),
    updated_at datetime(6) not null default current_timestamp(6),
    buyer_id varchar(19) primary key,
    total_paid decimal(24,2) not null,
    foreign key (buyer_id) references user_accounts(id),
    index idx_spending_top (total_paid desc,buyer_id asc)
);

-- 测试账号见 README。使用 BCrypt 密码摘要，ID 由项目雪花生成器预生成。
-- 与空库启动一致，系统初始化时没有登录操作者，审计时间使用表默认值。
-- 菜单、角色及授权对应 PermissionServiceImpl.initialize，配置对应 DataInitializer。
-- 仅初始化基础数据，不插入示例商品。
/*!40101 START TRANSACTION */;
insert into user_accounts (id, phone, password_hash, nickname, invite_code, status, points) values
    ('2137678670158884864', '13800000000', '$2a$10$co3wWxikwSIentGtE4KIY.rBIiCqXHdz2d9e0eyTv9lsge7VfL3eK', '系统管理员', 'SNAPADMIN', 1, 0.00);

insert into sys_role (id, code, name, builtin, user_access, admin_access, enabled, version) values
    ('2137678670217605120', 'USER', '普通用户', true, true, false, true, 0),
    ('2137678670221799424', 'ADMIN', '管理员', true, true, true, true, 0);

insert into sys_user_role (id, user_id, role_id) values
    ('2137678670225993728', '2137678670158884864', '2137678670217605120'),
    ('2137678670234382336', '2137678670158884864', '2137678670221799424');

insert into sys_menu (id, parent_id, side, kind, code, name, route_key, sort, visible, enabled, version) values
    ('2137678670242770944', null, 1, 2, 'member:UserHome', '抢购大厅', 'UserHome', 1, true, true, 0),
    ('2137678670263742464', null, 1, 2, 'member:Product', '商品列表', 'Product', 2, true, true, 0),
    ('2137678670267936768', null, 1, 2, 'member:Market', '闲置好物', 'Market', 3, true, true, 0),
    ('2137678670276325376', null, 1, 2, 'member:Warehouse', '我的仓库', 'Warehouse', 4, true, true, 0),
    ('2137678670284713984', null, 1, 2, 'member:Order', '我的订单', 'Order', 5, true, true, 0),
    ('2137678670293102592', null, 1, 2, 'member:Assets', '积分优惠券', 'Assets', 6, true, true, 0),
    ('2137678670301491200', null, 1, 2, 'member:Message', '站内信', 'Message', 7, true, true, 0),
    ('2137678670305685504', null, 1, 2, 'member:Profile', '个人资料', 'Profile', 8, true, true, 0),
    ('2137678670326657024', null, 2, 2, 'dashboard:read', '运营概览', 'Dashboard', 9, true, true, 0),
    ('2137678670335045632', null, 2, 2, 'product:read', '商品列表', 'AdminProduct', 10, true, true, 0),
    ('2137678670339239936', null, 2, 2, 'user:read', '用户与库存', 'AdminUser', 11, true, true, 0),
    ('2137678670343434240', null, 2, 2, 'order:read', '订单管理', 'AdminOrder', 12, true, true, 0),
    ('2137678670347628545', null, 2, 2, 'settings:read', '业务设置', 'AdminSettings', 13, true, true, 0),
    ('2137678670351822849', null, 2, 2, 'audit:read', '操作记录', 'AdminLog', 14, true, true, 0),
    ('2137678670356017153', null, 2, 2, 'role:read', '角色管理', 'AdminRole', 15, true, true, 0),
    ('2137678670360211457', null, 2, 2, 'menu:read', '菜单管理', 'AdminMenu', 16, true, true, 0),
    ('2137678670600000001', null, 2, 1, 'log:menu', '日志', null, 17, true, true, 0),
    ('2137678670368600064', '2137678670600000001', 2, 2, 'login-log:read', '登录日志', 'AdminLoginLog', 18, true, true, 0),
    ('2137678670372794368', '2137678670600000001', 2, 2, 'log-api:read', '接口日志', 'AdminApiLog', 19, true, true, 0),
    ('2137678670376988672', '2137678670600000001', 2, 2, 'log-business:read', '业务日志', 'AdminBusinessLog', 20, true, true, 0),
    ('2137678670381182976', '2137678670600000001', 2, 2, 'log-error:read', '异常日志', 'AdminErrorLog', 21, true, true, 0),
    ('2137678670385377280', '2137678670339239936', 2, 3, 'contact:read', 'contact:read', null, 22, false, true, 0),
    ('2137678670393765888', '2137678670339239936', 2, 3, 'coupon:grant', 'coupon:grant', null, 23, false, true, 0),
    ('2137678670402154496', '2137678670339239936', 2, 3, 'inventory:adjust', 'inventory:adjust', null, 24, false, true, 0),
    ('2137678670406348801', '2137678670339239936', 2, 3, 'inventory:list', 'inventory:list', null, 25, false, true, 0),
    ('2137678670410543105', '2137678670339239936', 2, 3, 'inventory:read', 'inventory:read', null, 26, false, true, 0),
    ('2137678670414737409', '2137678670339239936', 2, 3, 'inventory:remove', 'inventory:remove', null, 27, false, true, 0),
    ('2137678670423126016', '2137678670339239936', 2, 3, 'inventory:transfer', 'inventory:transfer', null, 28, false, true, 0),
    ('2137678670427320321', '2137678670339239936', 2, 3, 'inventory:unlist', 'inventory:unlist', null, 29, false, true, 0),
    ('2137678670431514625', '2137678670381182976', 2, 3, 'log-error:stack', 'log-error:stack', null, 30, false, true, 0),
    ('2137678670439903232', '2137678670360211457', 2, 3, 'menu:remove', 'menu:remove', null, 31, false, true, 0),
    ('2137678670444097537', '2137678670360211457', 2, 3, 'menu:write', 'menu:write', null, 32, false, true, 0),
    ('2137678670452486144', '2137678670339239936', 2, 3, 'points:grant', 'points:grant', null, 33, false, true, 0),
    ('2137678670456680448', '2137678670335045632', 2, 3, 'product:create', 'product:create', null, 34, false, true, 0),
    ('2137678670465069056', '2137678670335045632', 2, 3, 'product:delete', 'product:delete', null, 35, false, true, 0),
    ('2137678670473457664', '2137678670335045632', 2, 3, 'product:image', 'product:image', null, 36, false, true, 0),
    ('2137678670477651968', '2137678670335045632', 2, 3, 'product:online', 'product:online', null, 37, false, true, 0),
    ('2137678670486040576', '2137678670335045632', 2, 3, 'product:update', 'product:update', null, 38, false, true, 0),
    ('2137678670490234881', '2137678670356017153', 2, 3, 'role:grant', 'role:grant', null, 39, false, true, 0),
    ('2137678670498623488', '2137678670356017153', 2, 3, 'role:remove', 'role:remove', null, 40, false, true, 0),
    ('2137678670502817792', '2137678670356017153', 2, 3, 'role:write', 'role:write', null, 41, false, true, 0),
    ('2137678670507012097', '2137678670339239936', 2, 3, 'session:revoke', 'session:revoke', null, 42, false, true, 0),
    ('2137678670511206400', '2137678670347628545', 2, 3, 'settings:update', 'settings:update', null, 43, false, true, 0),
    ('2137678670519595008', '2137678670339239936', 2, 3, 'user-role:grant', 'user-role:grant', null, 44, false, true, 0),
    ('2137678670527983616', '2137678670339239936', 2, 3, 'user-role:read', 'user-role:read', null, 45, false, true, 0),
    ('2137678670536372224', '2137678670339239936', 2, 3, 'user:activate', 'user:activate', null, 46, false, true, 0),
    ('2137678670540566529', '2137678670339239936', 2, 3, 'user:ban', 'user:ban', null, 47, false, true, 0),
    ('2137678670548955136', '2137678670339239936', 2, 3, 'user:delete', 'user:delete', null, 48, false, true, 0),
    ('2137678670553149440', '2137678670339239936', 2, 3, 'user:detail', 'user:detail', null, 49, false, true, 0),
    ('2137678670557343744', '2137678670339239936', 2, 3, 'user:password', 'user:password', null, 50, false, true, 0),
    ('2137678670561538048', '2137678670339239936', 2, 3, 'user:phone', 'user:phone', null, 51, false, true, 0),
    ('2137678670565732353', '2137678670339239936', 2, 3, 'user:sensitive', 'user:sensitive', null, 52, false, true, 0),
    ('2137678670569926657', '2137678670339239936', 2, 3, 'user:update', 'user:update', null, 53, false, true, 0);

insert into sys_role_menu (id, role_id, menu_id) values
    ('2137678670255353856', '2137678670217605120', '2137678670242770944'),
    ('2137678670263742465', '2137678670217605120', '2137678670263742464'),
    ('2137678670272131072', '2137678670217605120', '2137678670267936768'),
    ('2137678670280519680', '2137678670217605120', '2137678670276325376'),
    ('2137678670288908288', '2137678670217605120', '2137678670284713984'),
    ('2137678670297296896', '2137678670217605120', '2137678670293102592'),
    ('2137678670301491201', '2137678670217605120', '2137678670301491200'),
    ('2137678670309879808', '2137678670217605120', '2137678670305685504'),
    ('2137678670330851328', '2137678670221799424', '2137678670326657024'),
    ('2137678670335045633', '2137678670221799424', '2137678670335045632'),
    ('2137678670339239937', '2137678670221799424', '2137678670339239936'),
    ('2137678670347628544', '2137678670221799424', '2137678670343434240'),
    ('2137678670351822848', '2137678670221799424', '2137678670347628545'),
    ('2137678670356017152', '2137678670221799424', '2137678670351822849'),
    ('2137678670360211456', '2137678670221799424', '2137678670356017153'),
    ('2137678670600000002', '2137678670221799424', '2137678670600000001'),
    ('2137678670364405760', '2137678670221799424', '2137678670360211457'),
    ('2137678670368600065', '2137678670221799424', '2137678670368600064'),
    ('2137678670372794369', '2137678670221799424', '2137678670372794368'),
    ('2137678670376988673', '2137678670221799424', '2137678670376988672'),
    ('2137678670381182977', '2137678670221799424', '2137678670381182976'),
    ('2137678670389571584', '2137678670221799424', '2137678670385377280'),
    ('2137678670397960192', '2137678670221799424', '2137678670393765888'),
    ('2137678670406348800', '2137678670221799424', '2137678670402154496'),
    ('2137678670410543104', '2137678670221799424', '2137678670406348801'),
    ('2137678670414737408', '2137678670221799424', '2137678670410543105'),
    ('2137678670418931712', '2137678670221799424', '2137678670414737409'),
    ('2137678670427320320', '2137678670221799424', '2137678670423126016'),
    ('2137678670431514624', '2137678670221799424', '2137678670427320321'),
    ('2137678670435708928', '2137678670221799424', '2137678670431514625'),
    ('2137678670444097536', '2137678670221799424', '2137678670439903232'),
    ('2137678670448291840', '2137678670221799424', '2137678670444097537'),
    ('2137678670452486145', '2137678670221799424', '2137678670452486144'),
    ('2137678670460874752', '2137678670221799424', '2137678670456680448'),
    ('2137678670469263360', '2137678670221799424', '2137678670465069056'),
    ('2137678670473457665', '2137678670221799424', '2137678670473457664'),
    ('2137678670481846272', '2137678670221799424', '2137678670477651968'),
    ('2137678670490234880', '2137678670221799424', '2137678670486040576'),
    ('2137678670494429184', '2137678670221799424', '2137678670490234881'),
    ('2137678670498623489', '2137678670221799424', '2137678670498623488'),
    ('2137678670507012096', '2137678670221799424', '2137678670502817792'),
    ('2137678670507012098', '2137678670221799424', '2137678670507012097'),
    ('2137678670515400704', '2137678670221799424', '2137678670511206400'),
    ('2137678670523789312', '2137678670221799424', '2137678670519595008'),
    ('2137678670532177920', '2137678670221799424', '2137678670527983616'),
    ('2137678670540566528', '2137678670221799424', '2137678670536372224'),
    ('2137678670544760832', '2137678670221799424', '2137678670540566529'),
    ('2137678670548955137', '2137678670221799424', '2137678670548955136'),
    ('2137678670553149441', '2137678670221799424', '2137678670553149440'),
    ('2137678670557343745', '2137678670221799424', '2137678670557343744'),
    ('2137678670565732352', '2137678670221799424', '2137678670561538048'),
    ('2137678670569926656', '2137678670221799424', '2137678670565732353'),
    ('2137678670574120960', '2137678670221799424', '2137678670569926657');

insert into business_config (config_key, config_value) values
    ('couponAmount', '50'),
    ('invitePointsPerYuan', '0.01'),
    ('purchasePointsPerYuan', '10');

commit;

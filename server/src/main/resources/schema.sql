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

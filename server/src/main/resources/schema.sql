create table if not exists admin_operations (
    id bigint auto_increment primary key,
    operator_id bigint not null,
    target_id bigint,
    operator_name varchar(80) not null,
    action varchar(80) not null,
    detail varchar(1000) not null,
    created_at datetime(6) not null
);

create table if not exists business_config (
    config_key varchar(40) primary key,
    config_value varchar(100) not null
);

create table if not exists coupons (
    id bigint auto_increment primary key,
    owner_id bigint not null,
    amount decimal(12,2) not null,
    used boolean not null,
    source varchar(100) not null,
    created_at datetime(6) not null
);

create table if not exists inventory_items (
    id bigint auto_increment primary key,
    owner_id bigint not null,
    order_id bigint,
    source_type varchar(24),
    product_id bigint,
    product_name varchar(120) not null,
    image_url varchar(1024),
    purchase_price decimal(12,2) not null,
    listing_price decimal(12,2),
    quantity int not null,
    status varchar(16) not null,
    online boolean not null,
    listing_reward_type varchar(16),
    listing_reward_granted boolean not null default false,
    created_at datetime(6) not null,
    listed_at datetime(6),
    updated_at datetime(6),
    index idx_inventory_owner (owner_id),
    index idx_inventory_order (order_id,owner_id,status),
    index idx_inventory_market (status,online)
);

create table if not exists inventory_orders (
    id bigint primary key,
    order_type varchar(24) not null,
    buyer_id bigint not null,
    seller_id bigint,
    inventory_id bigint not null,
    product_id bigint,
    product_name varchar(120) not null,
    image_url varchar(1024),
    quantity int not null,
    amount decimal(12,2) not null,
    points_discount decimal(12,2) not null,
    coupon_discount decimal(12,2) not null,
    simulated_paid decimal(12,2) not null,
    created_at datetime(6) not null,
    index idx_order_buyer_created (buyer_id,created_at),
    index idx_order_inventory (inventory_id)
);

create table if not exists notices (
    id bigint auto_increment primary key,
    owner_id bigint not null,
    title varchar(120) not null,
    content varchar(1000) not null,
    read_flag boolean not null,
    created_at datetime(6) not null,
    index idx_notice_owner (owner_id,read_flag)
);

create table if not exists points_ledger (
    id bigint auto_increment primary key,
    owner_id bigint not null,
    change_amount decimal(18,2) not null,
    change_type varchar(32) not null,
    memo varchar(255),
    created_at datetime(6) not null,
    index idx_points_owner (owner_id)
);

create table if not exists products (
    id bigint auto_increment primary key,
    name varchar(120) not null,
    image_url varchar(1024),
    description varchar(1000),
    price decimal(12,2) not null,
    total_quantity int not null,
    remaining_quantity int not null,
    sale_start_at datetime(6) not null,
    online boolean not null,
    created_at datetime(6) not null
);

create table if not exists purchase_receipts (
    id bigint auto_increment primary key,
    buyer_id bigint not null,
    request_id varchar(64) not null,
    product_id bigint not null,
    inventory_id bigint not null,
    paid_amount decimal(12,2) not null,
    points_to_use decimal(18,2) not null,
    coupon_id bigint,
    created_at datetime(6) not null,
    constraint uk_receipt_request unique (buyer_id, request_id)
);

create table if not exists user_accounts (
    id bigint auto_increment primary key,
    phone varchar(32) not null unique,
    password_hash varchar(255) not null,
    nickname varchar(64) not null,
    invite_code varchar(24) not null unique,
    inviter_id bigint,
    role varchar(16) not null,
    banned boolean not null,
    deleted boolean not null,
    points decimal(18,2) not null,
    full_name longtext,
    address longtext,
    bank_card longtext,
    wechat_code longtext,
    alipay_code longtext,
    avatar_url longtext,
    id_card longtext,
    created_at datetime(6) not null,
    index idx_user_inviter (inviter_id),
    index idx_user_nickname (nickname)
);

create table user_accounts (
    id varchar(19) primary key,
    is_delete tinyint not null default 0,
    created_by varchar(19),
    updated_by varchar(19),
    updated_at timestamp not null default current_timestamp,
    phone varchar(32) not null unique,
    password_hash varchar(255) not null,
    nickname varchar(64) not null,
    invite_code varchar(24) not null unique,
    inviter_id varchar(19),
    status smallint not null default 1,
    points decimal(18, 2) not null,
    full_name varchar(255),
    address varchar(512),
    bank_card varchar(128),
    wechat_code varchar(1024),
    alipay_code varchar(1024),
    avatar_url varchar(1024),
    id_card varchar(128),
    created_at timestamp not null
);

insert into user_accounts (id, phone, password_hash, nickname, invite_code, status, points,
                           full_name, address, bank_card, wechat_code, alipay_code, avatar_url, id_card, created_at)
values (9001, '13988888888', 'legacy-hash', '迁移用户', 'LEGACY01', 1, 0,
        '旧姓名', '旧地址', '旧银行卡', '旧微信收款码', '旧支付宝收款码', '旧头像', '旧身份证号', current_timestamp);

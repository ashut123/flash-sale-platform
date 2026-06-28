create table products (
    id bigint not null auto_increment,
    name varchar(255) not null,
    price decimal(19,2) not null,
    available_stock bigint not null,
    reserved_stock bigint not null,
    sale_start_time datetime(6) not null,
    sale_end_time datetime(6) not null,
    version bigint not null default 0,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    constraint chk_product_stock_non_negative check (available_stock >= 0 and reserved_stock >= 0),
    constraint chk_sale_window check (sale_end_time > sale_start_time)
) engine=InnoDB;

create table sale_orders (
    id bigint not null auto_increment,
    order_number varchar(64) not null,
    user_id bigint not null,
    product_id bigint not null,
    quantity integer not null,
    amount decimal(19,2) not null,
    status varchar(32) not null,
    idempotency_key varchar(128) not null,
    expires_at datetime(6) not null,
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    version bigint not null default 0,
    primary key (id),
    constraint uq_order_number unique (order_number),
    constraint uq_order_user_product unique (user_id, product_id),
    constraint chk_order_quantity_positive check (quantity > 0),
    constraint fk_orders_product foreign key (product_id) references products(id)
) engine=InnoDB;

create table payments (
    id bigint not null auto_increment,
    payment_number varchar(64) not null,
    order_id bigint not null,
    amount decimal(19,2) not null,
    payment_method varchar(32) not null,
    status varchar(32) not null,
    idempotency_key varchar(128) not null,
    force_status varchar(16),
    gateway_transaction_id varchar(128),
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    version bigint not null default 0,
    primary key (id),
    constraint uq_payment_number unique (payment_number),
    constraint uq_payment_order unique (order_id),
    constraint uq_payment_idempotency_key unique (idempotency_key),
    constraint fk_payments_order foreign key (order_id) references sale_orders(id)
) engine=InnoDB;

create table idempotency_records (
    id bigint not null auto_increment,
    scope varchar(64) not null,
    idempotency_key varchar(128) not null,
    payload_hash varchar(64) not null,
    resource_type varchar(64),
    resource_id varchar(128),
    created_at datetime(6) not null,
    updated_at datetime(6) not null,
    primary key (id),
    constraint uq_idempotency_scope_key unique (scope, idempotency_key)
) engine=InnoDB;

create table processed_events (
    id bigint not null auto_increment,
    processor varchar(64) not null,
    event_id varchar(128) not null,
    created_at datetime(6) not null,
    primary key (id),
    constraint uq_processed_processor_event unique (processor, event_id)
) engine=InnoDB;

create index idx_orders_expiry on sale_orders(status, expires_at);
create index idx_orders_product on sale_orders(product_id);
create index idx_payments_order on payments(order_id);

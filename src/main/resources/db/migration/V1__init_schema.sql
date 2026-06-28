create table products (
    id bigserial primary key,
    name varchar(255) not null,
    price numeric(19,2) not null,
    available_stock bigint not null,
    reserved_stock bigint not null,
    sale_start_time timestamp not null,
    sale_end_time timestamp not null,
    version bigint not null default 0,
    created_at timestamp not null,
    updated_at timestamp not null,
    constraint chk_product_stock_non_negative check (available_stock >= 0 and reserved_stock >= 0),
    constraint chk_sale_window check (sale_end_time > sale_start_time)
);

create table sale_orders (
    id bigserial primary key,
    order_number varchar(64) not null unique,
    user_id bigint not null,
    product_id bigint not null references products(id),
    quantity integer not null,
    amount numeric(19,2) not null,
    status varchar(32) not null,
    idempotency_key varchar(128) not null,
    expires_at timestamp not null,
    created_at timestamp not null,
    updated_at timestamp not null,
    version bigint not null default 0,
    constraint uq_order_user_product unique (user_id, product_id),
    constraint chk_order_quantity_positive check (quantity > 0)
);

create table payments (
    id bigserial primary key,
    payment_number varchar(64) not null unique,
    order_id bigint not null references sale_orders(id),
    amount numeric(19,2) not null,
    payment_method varchar(32) not null,
    status varchar(32) not null,
    idempotency_key varchar(128) not null unique,
    force_status varchar(16),
    gateway_transaction_id varchar(128),
    created_at timestamp not null,
    updated_at timestamp not null,
    version bigint not null default 0,
    constraint uq_payment_order unique (order_id)
);

create table idempotency_records (
    id bigserial primary key,
    scope varchar(64) not null,
    idempotency_key varchar(128) not null,
    payload_hash varchar(64) not null,
    resource_type varchar(64),
    resource_id varchar(128),
    created_at timestamp not null,
    updated_at timestamp not null,
    constraint uq_idempotency_scope_key unique (scope, idempotency_key)
);

create table processed_events (
    id bigserial primary key,
    processor varchar(64) not null,
    event_id varchar(128) not null,
    created_at timestamp not null,
    constraint uq_processed_processor_event unique (processor, event_id)
);

create index idx_orders_expiry on sale_orders(status, expires_at);
create index idx_orders_product on sale_orders(product_id);
create index idx_payments_order on payments(order_id);

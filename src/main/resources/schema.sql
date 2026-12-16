-- =====================================================================
-- Campus Eats — Relational Schema (MySQL + H2 compatible)
-- Single source of truth; Hibernate is set to ddl-auto=validate.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    user_id               BIGINT        NOT NULL AUTO_INCREMENT,
    full_name             VARCHAR(160)  NOT NULL,
    email                 VARCHAR(255)  NOT NULL,
    password_hash         VARCHAR(255)  NOT NULL,
    phone_number          VARCHAR(40),
    role                  VARCHAR(20)   NOT NULL CHECK (role IN ('BUYER','SELLER','ADMIN')),
    account_status        VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE','SUSPENDED','CLOSED')),
    auth_provider         VARCHAR(20)   NOT NULL DEFAULT 'LOCAL' CHECK (auth_provider IN ('LOCAL','GOOGLE')),
    provider_id           VARCHAR(255),
    campus_wallet_balance DECIMAL(12,2) NOT NULL DEFAULT 0.00 CHECK (campus_wallet_balance >= 0),
    kitchen_rush_mode     BOOLEAN       NOT NULL DEFAULT FALSE,
    version               BIGINT        NOT NULL DEFAULT 0,
    created_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_role (role),
    INDEX idx_users_email (email)
);

CREATE TABLE IF NOT EXISTS products (
    product_id            BIGINT        NOT NULL AUTO_INCREMENT,
    seller_id             BIGINT        NOT NULL,
    product_name          VARCHAR(200)  NOT NULL,
    description           VARCHAR(2000),
    price                 DECIMAL(12,2) NOT NULL CHECK (price >= 0),
    available_quantity    INT           NOT NULL DEFAULT 0 CHECK (available_quantity >= 0),
    category              VARCHAR(100),
    image_url             VARCHAR(500),
    dietary_type          VARCHAR(20)   NOT NULL DEFAULT 'VEG' CHECK (dietary_type IN ('VEG','NON_VEG','EGG')),
    prep_time_mins        INT           NOT NULL DEFAULT 10 CHECK (prep_time_mins >= 1),
    is_rapid_ready        BOOLEAN       NOT NULL DEFAULT FALSE,
    rating_average        DECIMAL(3,2)  NOT NULL DEFAULT 0.00,
    rating_count          INT           NOT NULL DEFAULT 0,
    discount_percent      INT           NOT NULL DEFAULT 0 CHECK (discount_percent >= 0 AND discount_percent <= 90),
    is_closing_special    BOOLEAN       NOT NULL DEFAULT FALSE,
    customization_options VARCHAR(1000),
    product_status        VARCHAR(20)   NOT NULL DEFAULT 'ACTIVE' CHECK (product_status IN ('ACTIVE','INACTIVE','OUT_OF_STOCK')),
    version               BIGINT        NOT NULL DEFAULT 0,
    created_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at            TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (product_id),
    CONSTRAINT fk_products_seller FOREIGN KEY (seller_id) REFERENCES users(user_id),
    INDEX idx_products_seller (seller_id),
    INDEX idx_products_status (product_status),
    INDEX idx_products_category (category),
    INDEX idx_products_name (product_name)
);

CREATE TABLE IF NOT EXISTS carts (
    cart_id      BIGINT       NOT NULL AUTO_INCREMENT,
    buyer_id     BIGINT       NOT NULL,
    created_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at   TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (cart_id),
    CONSTRAINT uk_carts_buyer UNIQUE (buyer_id),
    CONSTRAINT fk_carts_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE CASCADE,
    INDEX idx_carts_buyer (buyer_id)
);

CREATE TABLE IF NOT EXISTS cart_items (
    cart_item_id    BIGINT        NOT NULL AUTO_INCREMENT,
    cart_id         BIGINT        NOT NULL,
    product_id      BIGINT        NOT NULL,
    quantity        INT           NOT NULL CHECK (quantity > 0),
    selected_addons VARCHAR(500),
    addon_price     DECIMAL(12,2) NOT NULL DEFAULT 0.00 CHECK (addon_price >= 0),
    added_at        TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (cart_item_id),
    CONSTRAINT uk_cart_items_cart_product UNIQUE (cart_id, product_id),
    CONSTRAINT fk_cart_items_cart FOREIGN KEY (cart_id) REFERENCES carts(cart_id) ON DELETE CASCADE,
    CONSTRAINT fk_cart_items_product FOREIGN KEY (product_id) REFERENCES products(product_id),
    INDEX idx_cart_items_cart (cart_id),
    INDEX idx_cart_items_product (product_id)
);

CREATE TABLE IF NOT EXISTS addresses (
    address_id    BIGINT       NOT NULL AUTO_INCREMENT,
    buyer_id      BIGINT       NOT NULL,
    full_address  VARCHAR(500) NOT NULL,
    city          VARCHAR(100) NOT NULL,
    state         VARCHAR(100),
    postal_code   VARCHAR(20),
    is_default    BOOLEAN      NOT NULL DEFAULT FALSE,
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (address_id),
    CONSTRAINT fk_addresses_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE CASCADE,
    INDEX idx_addresses_buyer (buyer_id)
);

CREATE TABLE IF NOT EXISTS pickup_slots (
    slot_id       BIGINT      NOT NULL AUTO_INCREMENT,
    slot_date     DATE        NOT NULL,
    start_time    TIME        NOT NULL,
    end_time      TIME        NOT NULL,
    label         VARCHAR(80) NOT NULL,
    max_capacity  INT         NOT NULL DEFAULT 25 CHECK (max_capacity > 0),
    booked_count  INT         NOT NULL DEFAULT 0 CHECK (booked_count >= 0),
    is_asap       BOOLEAN     NOT NULL DEFAULT FALSE,
    status        VARCHAR(20) NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN','FULL','CLOSED')),
    PRIMARY KEY (slot_id),
    INDEX idx_pickup_slots_date (slot_date),
    INDEX idx_pickup_slots_status (status)
);

CREATE TABLE IF NOT EXISTS orders (
    order_id                BIGINT        NOT NULL AUTO_INCREMENT,
    order_number            VARCHAR(64)   NOT NULL,
    buyer_id                BIGINT        NOT NULL,
    delivery_address_id     BIGINT,
    slot_id                 BIGINT,
    pickup_token            VARCHAR(64),
    pickup_otp              VARCHAR(12),
    loyalty_points_redeemed INT           NOT NULL DEFAULT 0,
    loyalty_discount        DECIMAL(12,2) NOT NULL DEFAULT 0.00,
    total_amount            DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    order_status            VARCHAR(20)   NOT NULL DEFAULT 'PENDING' CHECK (order_status IN ('PENDING','CONFIRMED','PREPARING','READY_FOR_PICKUP','COLLECTED','PROCESSING','SHIPPED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED','FAILED')),
    payment_status          VARCHAR(20)   NOT NULL DEFAULT 'PENDING' CHECK (payment_status IN ('PENDING','PAID','FAILED','REFUNDED')),
    created_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at              TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (order_id),
    CONSTRAINT uk_orders_order_number UNIQUE (order_number),
    CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id),
    CONSTRAINT fk_orders_address FOREIGN KEY (delivery_address_id) REFERENCES addresses(address_id),
    CONSTRAINT fk_orders_slot FOREIGN KEY (slot_id) REFERENCES pickup_slots(slot_id),
    INDEX idx_orders_buyer (buyer_id),
    INDEX idx_orders_status (order_status),
    INDEX idx_orders_number (order_number),
    INDEX idx_orders_token (pickup_token)
);

CREATE TABLE IF NOT EXISTS seller_sub_orders (
    sub_order_id     BIGINT        NOT NULL AUTO_INCREMENT,
    order_id         BIGINT        NOT NULL,
    seller_id        BIGINT        NOT NULL,
    total_amount     DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    sub_order_status VARCHAR(20)   NOT NULL DEFAULT 'PENDING' CHECK (sub_order_status IN ('PENDING','CONFIRMED','PREPARING','READY_FOR_PICKUP','COLLECTED','REJECTED','PROCESSING','SHIPPED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED','FAILED')),
    collected_at     TIMESTAMP     NULL,
    created_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (sub_order_id),
    CONSTRAINT fk_sub_orders_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    CONSTRAINT fk_sub_orders_seller FOREIGN KEY (seller_id) REFERENCES users(user_id),
    INDEX idx_sub_orders_seller (seller_id),
    INDEX idx_sub_orders_order (order_id),
    INDEX idx_sub_orders_status (sub_order_status)
);

CREATE TABLE IF NOT EXISTS order_items (
    order_item_id   BIGINT        NOT NULL AUTO_INCREMENT,
    sub_order_id    BIGINT        NOT NULL,
    order_id        BIGINT        NOT NULL,
    product_id      BIGINT        NOT NULL,
    seller_id       BIGINT        NOT NULL,
    quantity        INT           NOT NULL CHECK (quantity > 0),
    unit_price      DECIMAL(12,2) NOT NULL CHECK (unit_price >= 0),
    subtotal        DECIMAL(12,2) NOT NULL CHECK (subtotal >= 0),
    selected_addons VARCHAR(500),
    item_status     VARCHAR(20)   NOT NULL DEFAULT 'PENDING' CHECK (item_status IN ('PENDING','CONFIRMED','PREPARING','READY_FOR_PICKUP','COLLECTED','REJECTED','PROCESSING','SHIPPED','DELIVERED','CANCELLED','FAILED')),
    created_at      TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (order_item_id),
    CONSTRAINT fk_order_items_sub_order FOREIGN KEY (sub_order_id) REFERENCES seller_sub_orders(sub_order_id) ON DELETE CASCADE,
    CONSTRAINT fk_order_items_order FOREIGN KEY (order_id) REFERENCES orders(order_id),
    CONSTRAINT fk_order_items_product FOREIGN KEY (product_id) REFERENCES products(product_id),
    INDEX idx_order_items_sub_order (sub_order_id),
    INDEX idx_order_items_order (order_id),
    INDEX idx_order_items_product (product_id)
);

CREATE TABLE IF NOT EXISTS payments (
    payment_id         BIGINT       NOT NULL AUTO_INCREMENT,
    order_id           BIGINT       NOT NULL,
    payment_method     VARCHAR(20)  NOT NULL CHECK (payment_method IN ('COD','CAMPUS_WALLET','ONLINE_PENDING','ONLINE_VERIFIED')),
    payment_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (payment_status IN ('PENDING','PAID','FAILED','REFUNDED')),
    transaction_ref    VARCHAR(255),
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (payment_id),
    CONSTRAINT uk_payments_order UNIQUE (order_id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    INDEX idx_payments_order (order_id)
);

CREATE TABLE IF NOT EXISTS combo_deals (
    combo_id             BIGINT        NOT NULL AUTO_INCREMENT,
    seller_id            BIGINT        NOT NULL,
    title                VARCHAR(200)  NOT NULL,
    description          VARCHAR(500),
    primary_product_id   BIGINT        NOT NULL,
    secondary_product_id BIGINT        NOT NULL,
    combo_price          DECIMAL(12,2) NOT NULL CHECK (combo_price >= 0),
    is_active            BOOLEAN       NOT NULL DEFAULT TRUE,
    created_at           TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (combo_id),
    CONSTRAINT fk_combo_seller FOREIGN KEY (seller_id) REFERENCES users(user_id),
    CONSTRAINT fk_combo_p1 FOREIGN KEY (primary_product_id) REFERENCES products(product_id),
    CONSTRAINT fk_combo_p2 FOREIGN KEY (secondary_product_id) REFERENCES products(product_id),
    INDEX idx_combo_seller (seller_id),
    INDEX idx_combo_active (is_active)
);

CREATE TABLE IF NOT EXISTS loyalty_accounts (
    loyalty_id      BIGINT    NOT NULL AUTO_INCREMENT,
    buyer_id        BIGINT    NOT NULL,
    points_balance  INT       NOT NULL DEFAULT 0 CHECK (points_balance >= 0),
    lifetime_points INT       NOT NULL DEFAULT 0 CHECK (lifetime_points >= 0),
    updated_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (loyalty_id),
    CONSTRAINT uk_loyalty_buyer UNIQUE (buyer_id),
    CONSTRAINT fk_loyalty_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id) ON DELETE CASCADE
);

CREATE TABLE IF NOT EXISTS reviews (
    review_id  BIGINT        NOT NULL AUTO_INCREMENT,
    product_id BIGINT        NOT NULL,
    buyer_id   BIGINT        NOT NULL,
    order_id   BIGINT        NOT NULL,
    rating     INT           NOT NULL CHECK (rating >= 1 AND rating <= 5),
    comment    VARCHAR(1000),
    created_at TIMESTAMP     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (review_id),
    CONSTRAINT uk_reviews_order_product UNIQUE (order_id, product_id),
    CONSTRAINT fk_reviews_product FOREIGN KEY (product_id) REFERENCES products(product_id) ON DELETE CASCADE,
    CONSTRAINT fk_reviews_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id),
    CONSTRAINT fk_reviews_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    INDEX idx_reviews_product (product_id)
);

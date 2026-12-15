-- =====================================================================
-- Campus Eats — Relational Schema (MySQL + H2 compatible)
-- Single source of truth; Hibernate is set to ddl-auto=validate.
-- =====================================================================

CREATE TABLE IF NOT EXISTS users (
    user_id           BIGINT       NOT NULL AUTO_INCREMENT,
    full_name         VARCHAR(160) NOT NULL,
    email             VARCHAR(255) NOT NULL,
    password_hash     VARCHAR(255) NOT NULL,
    phone_number      VARCHAR(40),
    role              VARCHAR(20)  NOT NULL CHECK (role IN ('BUYER','SELLER','ADMIN')),
    account_status    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (account_status IN ('ACTIVE','SUSPENDED','CLOSED')),
    auth_provider     VARCHAR(20)  NOT NULL DEFAULT 'LOCAL' CHECK (auth_provider IN ('LOCAL','GOOGLE')),
    provider_id       VARCHAR(255),
    version           BIGINT       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (user_id),
    CONSTRAINT uk_users_email UNIQUE (email),
    INDEX idx_users_role (role),
    INDEX idx_users_email (email)
);

CREATE TABLE IF NOT EXISTS products (
    product_id        BIGINT       NOT NULL AUTO_INCREMENT,
    seller_id         BIGINT       NOT NULL,
    product_name      VARCHAR(200) NOT NULL,
    description       VARCHAR(2000),
    price             DECIMAL(12,2) NOT NULL CHECK (price >= 0),
    available_quantity INT         NOT NULL DEFAULT 0 CHECK (available_quantity >= 0),
    category          VARCHAR(100),
    image_url         VARCHAR(500),
    product_status    VARCHAR(20)  NOT NULL DEFAULT 'ACTIVE' CHECK (product_status IN ('ACTIVE','INACTIVE','OUT_OF_STOCK')),
    version           BIGINT       NOT NULL DEFAULT 0,
    created_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at        TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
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
    cart_item_id  BIGINT   NOT NULL AUTO_INCREMENT,
    cart_id       BIGINT   NOT NULL,
    product_id    BIGINT   NOT NULL,
    quantity      INT      NOT NULL CHECK (quantity > 0),
    added_at      TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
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

CREATE TABLE IF NOT EXISTS orders (
    order_id         BIGINT       NOT NULL AUTO_INCREMENT,
    order_number     VARCHAR(64)  NOT NULL,
    buyer_id         BIGINT       NOT NULL,
    delivery_address_id BIGINT   NOT NULL,
    total_amount     DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    order_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (order_status IN ('PENDING','CONFIRMED','PROCESSING','SHIPPED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED','FAILED')),
    payment_status   VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (payment_status IN ('PENDING','PAID','FAILED','REFUNDED')),
    created_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at       TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (order_id),
    CONSTRAINT uk_orders_order_number UNIQUE (order_number),
    CONSTRAINT fk_orders_buyer FOREIGN KEY (buyer_id) REFERENCES users(user_id),
    CONSTRAINT fk_orders_address FOREIGN KEY (delivery_address_id) REFERENCES addresses(address_id),
    INDEX idx_orders_buyer (buyer_id),
    INDEX idx_orders_status (order_status),
    INDEX idx_orders_number (order_number)
);

CREATE TABLE IF NOT EXISTS seller_sub_orders (
    sub_order_id    BIGINT       NOT NULL AUTO_INCREMENT,
    order_id        BIGINT       NOT NULL,
    seller_id       BIGINT       NOT NULL,
    total_amount    DECIMAL(12,2) NOT NULL CHECK (total_amount >= 0),
    sub_order_status VARCHAR(20) NOT NULL DEFAULT 'PENDING' CHECK (sub_order_status IN ('PENDING','CONFIRMED','REJECTED','PROCESSING','SHIPPED','OUT_FOR_DELIVERY','DELIVERED','CANCELLED','FAILED')),
    created_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at      TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (sub_order_id),
    CONSTRAINT fk_sub_orders_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    CONSTRAINT fk_sub_orders_seller FOREIGN KEY (seller_id) REFERENCES users(user_id),
    INDEX idx_sub_orders_seller (seller_id),
    INDEX idx_sub_orders_order (order_id),
    INDEX idx_sub_orders_status (sub_order_status)
);

CREATE TABLE IF NOT EXISTS order_items (
    order_item_id BIGINT       NOT NULL AUTO_INCREMENT,
    sub_order_id  BIGINT       NOT NULL,
    order_id      BIGINT       NOT NULL,
    product_id    BIGINT       NOT NULL,
    seller_id     BIGINT       NOT NULL,
    quantity      INT          NOT NULL CHECK (quantity > 0),
    unit_price    DECIMAL(12,2) NOT NULL CHECK (unit_price >= 0),
    subtotal      DECIMAL(12,2) NOT NULL CHECK (subtotal >= 0),
    item_status   VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (item_status IN ('PENDING','CONFIRMED','REJECTED','PROCESSING','SHIPPED','DELIVERED','CANCELLED','FAILED')),
    created_at    TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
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
    payment_method     VARCHAR(20)  NOT NULL CHECK (payment_method IN ('COD','ONLINE_PENDING','ONLINE_VERIFIED')),
    payment_status     VARCHAR(20)  NOT NULL DEFAULT 'PENDING' CHECK (payment_status IN ('PENDING','PAID','FAILED','REFUNDED')),
    transaction_ref    VARCHAR(255),
    created_at         TIMESTAMP    NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (payment_id),
    CONSTRAINT uk_payments_order UNIQUE (order_id),
    CONSTRAINT fk_payments_order FOREIGN KEY (order_id) REFERENCES orders(order_id) ON DELETE CASCADE,
    INDEX idx_payments_order (order_id)
);

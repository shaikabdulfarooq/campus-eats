# Campus Eats

Campus Eats is a pure-Java full-stack multi-seller campus marketplace built with **Spring Boot 3.4**, **Java 25**, **Spring Data JPA / Hibernate**, **MySQL**, **Spring Security**, **Thymeleaf**, **HTMX**, and **Tailwind CSS**—packaged as a single executable JAR.

---

## Architecture & Tech Stack

- **Backend & Web:** Java 25, Spring Boot 3.4 (`spring-boot-starter-web`, `spring-boot-starter-validation`, `spring-boot-starter-security`)
- **Database:** MySQL 8+ (production) & H2 in MySQL mode (isolated integration tests) via Spring Data JPA + Hibernate (`ddl-auto: validate` against `src/main/resources/schema.sql`)
- **Frontend (100% Server-Side Java):** Thymeleaf + `thymeleaf-extras-springsecurity6` + HTMX 2.x + Tailwind CSS (minimalistic white theme)
- **Build:** Apache Maven (`mvn clean test package`) with Lombok `1.18.38` (OpenJDK 25 compatible)

---

## Relational SQL Schema & Entity Relationships

Defined in [`src/main/resources/schema.sql`](src/main/resources/schema.sql):

- `users` (`user_id` PK, `full_name`, `email` UNIQUE, `password_hash`, `phone_number`, `role` [`BUYER`, `SELLER`, `ADMIN`], `account_status`, `created_at`, `updated_at`)
- `products` (`product_id` PK, `seller_id` FK → `users.user_id`, `product_name`, `description`, `price`, `available_quantity`, `category`, `image_url`, `product_status` [`ACTIVE`, `INACTIVE`, `OUT_OF_STOCK`], `version`, `created_at`, `updated_at`)
- `carts` (`cart_id` PK, `buyer_id` UNIQUE FK → `users.user_id`)
- `cart_items` (`cart_item_id` PK, `cart_id` FK → `carts.cart_id`, `product_id` FK → `products.product_id`, `quantity`, `added_at`)
- `addresses` (`address_id` PK, `buyer_id` FK → `users.user_id`, `full_address`, `city`, `state`, `postal_code`, `is_default`, `created_at`)
- `orders` (`order_id` PK, `order_number` UNIQUE, `buyer_id` FK → `users.user_id`, `delivery_address_id` FK → `addresses.address_id`, `total_amount`, `order_status`, `payment_status`, `created_at`, `updated_at`)
- `seller_sub_orders` (`sub_order_id` PK, `order_id` FK → `orders.order_id`, `seller_id` FK → `users.user_id`, `total_amount`, `sub_order_status`, `created_at`, `updated_at`)
- `order_items` (`order_item_id` PK, `sub_order_id` FK → `seller_sub_orders.sub_order_id`, `order_id` FK → `orders.order_id`, `product_id` FK → `products.product_id`, `seller_id`, `quantity`, `unit_price`, `subtotal`, `item_status`)
- `payments` (`payment_id` PK, `order_id` UNIQUE FK → `orders.order_id`, `payment_method` [`COD`, `ONLINE_PENDING`, `ONLINE_VERIFIED`], `payment_status`, `transaction_ref`, `created_at`)

### Concurrency & Inventory Guarantees
- Adding/updating items in a cart **never** deducts `products.available_quantity`.
- Checkout (`CheckoutService.placeOrder`) runs inside `@Transactional`, acquires `PESSIMISTIC_WRITE` row locks in deterministic `product_id` order to prevent deadlocks, validates live `ACTIVE` status and stock, computes totals strictly from database `products.price`, and executes an atomic conditional decrement (`WHERE product_id = :id AND available_quantity >= :qty`).
- Buyer order cancellations (eligible `PENDING` / `CONFIRMED`) and seller rejections (`PENDING` → `REJECTED`) atomically restore `available_quantity`.

---

## Web & REST Endpoints

### Authentication & Public Discovery
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/` | Redirects to Marketplace or role dashboard |
| `GET` | `/products`, `/products/{id}` | Public product discovery, search, category filter & detail |
| `GET` / `POST` | `/auth/buyer/login`, `/auth/buyer/register` | Buyer login & registration (`ROLE_BUYER`) |
| `GET` / `POST` | `/auth/seller/login`, `/auth/seller/register` | Seller login & registration (`ROLE_SELLER`) |
| `POST` | `/auth/logout` | Session invalidation & logout |
| `GET` | `/api/public/products`, `/api/public/products/{id}`, `/api/public/categories` | Public JSON catalog endpoints |

### Buyer Endpoints (`ROLE_BUYER` only)
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/buyer/dashboard` | Buyer overview, active orders, saved addresses |
| `GET` | `/buyer/cart` | Live-validated shopping cart |
| `POST` | `/buyer/cart/add`, `/buyer/cart/update/{id}`, `/buyer/cart/remove/{id}` | HTMX / MVC cart mutations |
| `GET` / `POST` | `/buyer/checkout` | Delivery address, payment method, atomic order placement |
| `GET` | `/buyer/orders`, `/buyer/orders/{id}` | Unified order history & multi-seller sub-order tracker |
| `POST` | `/buyer/orders/{id}/cancel` | Cancel eligible order & restore stock |
| `GET` / `POST` | `/buyer/profile`, `/buyer/addresses` | Profile, password & address book management |
| `GET/POST/PUT/DELETE` | `/api/buyer/cart/**`, `/api/buyer/addresses/**`, `/api/buyer/checkout`, `/api/buyer/orders/**` | Buyer JSON REST API (RFC 7807 `ProblemDetail` errors) |

### Seller Endpoints (`ROLE_SELLER` only)
| Method | Path | Description |
| :--- | :--- | :--- |
| `GET` | `/seller/dashboard` | Revenue KPIs, low-stock alerts (`<= 5`), recent orders |
| `GET` / `POST` | `/seller/products`, `/seller/products/{id}/edit`, `/seller/products/{id}/toggle`, `/seller/products/{id}/delete` | Seller-scoped product CRUD & status toggles |
| `GET` / `POST` | `/seller/orders`, `/seller/orders/{subOrderId}/status` | Seller-scoped sub-order fulfillment & state machine transitions |
| `GET` / `POST` | `/seller/profile` | Seller profile & password management |
| `GET/POST/PUT/PATCH/DELETE` | `/api/seller/analytics`, `/api/seller/products/**`, `/api/seller/orders/**` | Seller JSON REST API (RFC 7807 `ProblemDetail` errors) |

---

## Local Setup & Running

### 1. MySQL Database Setup
```sql
CREATE DATABASE campus_eats CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
CREATE USER 'campus_eats'@'localhost' IDENTIFIED BY 'your_password';
GRANT ALL PRIVILEGES ON campus_eats.* TO 'campus_eats'@'localhost';
FLUSH PRIVILEGES;
```

### 2. Environment Variables
```bash
export DB_URL="jdbc:mysql://localhost:3306/campus_eats?useSSL=false&allowPublicKeyRetrieval=true&serverTimezone=UTC"
export DB_USERNAME="campus_eats"
export DB_PASSWORD="your_password"
```

### 3. Build, Test & Run
```bash
# Run isolated H2 integration & concurrency tests and build executable JAR
mvn clean test package

# Run the application
mvn spring-boot:run
# or: java -jar target/campus-eats-0.0.1-SNAPSHOT.jar
```

Application runs at `http://localhost:8080`.

### Google OAuth 2.0 Sign-In Setup

1. Open [Google Cloud Console — Credentials](https://console.cloud.google.com/apis/credentials) and create an **OAuth 2.0 Client ID** (**Web application**).
2. Add `http://localhost:8080/login/oauth2/code/google` under **Authorized redirect URIs**.
3. Export the credentials before starting the application:
   ```bash
   export GOOGLE_CLIENT_ID=your-client-id.apps.googleusercontent.com
   export GOOGLE_CLIENT_SECRET=your-client-secret
   mvn spring-boot:run
   ```
   If `GOOGLE_CLIENT_ID` is not set (`disabled`), standard email/password sign-in continues to work and clicking **Continue with Google** displays a helpful configuration notice on `/auth/login`.

<div align="center">

<img src="src/main/resources/static/images/logo.png" alt="Campus Eats Logo" width="120"/>

# Campus Eats

### Order Ahead. Skip the Queue. Collect Your Food.

A digital campus food-ordering platform connecting students and canteen vendors through a unified marketplace.

[![Live Website](https://img.shields.io/badge/Live_Website-Campus_Eats-000000?style=for-the-badge&logo=googlechrome&logoColor=white)](https://campus-eats-rq0s.onrender.com/products)

</div>

---

## About Campus Eats

Campus Eats is an online food-ordering platform designed specifically for educational institutions. It simplifies the traditional canteen experience by allowing students to browse menus, order meals in advance, schedule pickup times and collect their food without waiting in long queues.

The platform also provides canteen vendors with a dedicated dashboard to manage food listings, inventory, incoming orders and kitchen operations.

## How Campus Eats Works

```mermaid
flowchart TD
    A[Browse Food Marketplace] --> B[Sign In as Buyer]
    B --> C[Select Food Items]
    C --> D[Add Items to Cart]
    D --> E[Choose Pickup Slot and Payment Method]
    E --> F{Stock and Slot Available?}
    F -->|No| C
    F -->|Yes| G[Order Successfully Placed]
    G --> H[Seller Receives Order]
    H --> I[Food Preparation]
    I --> J[Ready for Pickup]
    J --> K[QR or OTP Verification]
    K --> L[Order Collected]
    L --> M[Earn Loyalty Points and Review]
```

---

## Student Portal

The student portal provides a complete food-ordering experience.

### 1. Account Registration and Login

Students can create an account or sign in using their registered credentials. Google sign-in is also available when configured.

### 2. Explore the Marketplace

Students can browse available food items and view:

- Product images and descriptions
- Food prices
- Available quantities
- Estimated preparation times
- Vegetarian, egg and non-vegetarian classifications
- Customer ratings and reviews
- Combo deals
- Rapid Grab items

Search, category filters and sorting options help students find their preferred meals quickly.

### 3. Shopping Cart

Students can add food items from multiple canteen vendors into a single shopping cart.

The cart allows students to:

- Increase or decrease quantities
- Remove unwanted items
- Review selected products
- Check the total order amount
- Proceed to checkout

### 4. Pickup Slot Booking

Students can select an available pickup time according to their college schedule.

Each pickup slot has a limited booking capacity. Once a slot becomes full, students must choose another available time.

This helps manage overcrowding during lunch hours and class breaks.

### 5. Checkout and Payment

Students can review their order, apply available loyalty points and choose a payment option.

| Payment Method | Description |
|---|---|
| Pay at Counter | Pay using cash or UPI when collecting the order. |
| Campus Wallet | Use the available in-app wallet balance. |
| Online Verified | Demonstration payment option with immediate order confirmation. |

> The current wallet top-up and online-verified payment functionality are demonstration features and do not include independently verified payment gateway transactions.

### 6. Live Order Tracking

After placing an order, students can monitor its progress directly through the website.

| Order Status | Description |
|---|---|
| Pending | Order is awaiting confirmation. |
| Confirmed | Order has been confirmed. |
| Preparing | The canteen is preparing the food. |
| Ready for Pickup | Food is ready for collection. |
| Collected | The student has collected the order. |
| Cancelled | An eligible order has been cancelled. |
| Rejected | The seller has declined the order. |

### 7. QR Code and OTP Verification

Every successfully placed order generates a unique pickup QR code and a six-digit OTP.

Students can present either credential at the canteen counter. The seller verifies the pickup token or OTP before recording the order as collected.

### 8. Loyalty Points and Reviews

Students can earn loyalty points on eligible collected orders.

- Earn 1 loyalty point for every ₹10 spent.
- Redeem 1 loyalty point for a ₹1 discount.
- View available loyalty points from the student profile.
- Submit ratings and reviews for completed purchases.

---

## Seller Portal

The seller portal enables canteen vendors to manage their digital storefront and daily operations independently.

### Dashboard

Sellers can monitor:

- Total revenue
- Today's revenue
- Incoming orders
- Recent orders
- Active products
- Low-stock alerts
- Customer demand patterns

### Product Management

Sellers can:

- Add new food items
- Update product information
- Modify prices
- Upload product image URLs
- Manage available quantities
- Set dietary classifications
- Configure preparation times
- Activate or deactivate listings
- Create combo deals
- Identify Rapid Grab products

### Order Management

Sellers receive their assigned orders through a dedicated kitchen order interface.

```mermaid
flowchart LR
    A[Pending] --> B[Confirmed]
    B --> C[Preparing]
    C --> D[Ready for Pickup]
    D --> E[Collected]
    A --> F[Rejected]
    A --> G[Cancelled]
    B --> G
```

Each seller manages only their own products and assigned order tickets.

### Kitchen Rush Mode

During peak hours, sellers can enable Kitchen Rush Mode.

This adds an additional 10 minutes to the relevant preparation estimate, helping students account for increased kitchen demand.

### Pickup Verification

Sellers can verify a student's unique QR token or six-digit OTP before handing over the order and recording collection.

---

## Intelligent Inventory Management

Campus Eats manages inventory based on successful order placement rather than shopping cart activity.

For example, suppose a canteen has only **10 burgers** available.

- Multiple students can add burgers to their respective carts.
- Adding products to a cart does not reserve stock.
- Available stock is checked again during checkout.
- Inventory is deducted when an order is successfully placed.
- Orders exceeding the remaining quantity are prevented.
- Eligible cancellations and rejections restore stock.

This prevents overselling when multiple students attempt to purchase the same food item simultaneously.

---

## Multi-Vendor Ordering

Students can purchase products from different canteen vendors using a single shopping cart.

```mermaid
flowchart TD
    A[Student Shopping Cart] --> B[Single Checkout]
    B --> C[Main Order]
    C --> D[Vendor A Order]
    C --> E[Vendor B Order]
    C --> F[Vendor C Order]
    D --> G[Individual Preparation]
    E --> G
    F --> G
    G --> H[Student Order Tracking]
```

Campus Eats automatically separates the main order into vendor-specific order tickets, allowing every seller to independently manage their assigned food items.

---

## Key Features

| Feature | Description |
|---|---|
| Role-Based Accounts | Separate buyer and seller portals. |
| Food Marketplace | Search, browse, filter and compare food items. |
| Multi-Vendor Cart | Order from multiple canteen vendors. |
| Pickup Scheduling | Book capacity-controlled pickup slots. |
| Live Order Tracking | Receive kitchen status updates. |
| QR and OTP Verification | Identify and verify order collection. |
| Inventory Management | Prevent overselling during simultaneous checkout. |
| Campus Wallet | In-app wallet balance management. |
| Loyalty Rewards | Earn and redeem points. |
| Combo Deals | Purchase discounted food bundles. |
| Rapid Grab | Discover quick-preparation food items. |
| Kitchen Rush Mode | Adjust preparation estimates during peak hours. |
| Seller Analytics | Monitor revenue, orders and inventory. |
| Verified Reviews | Rate previously purchased food items. |

---

## Problems Campus Eats Addresses

- Long queues at college canteens.
- Overcrowding during lunch breaks.
- Limited time between classes.
- Unorganized food-ordering processes.
- Uncertain food availability.
- Difficulties managing simultaneous orders.
- Lack of order preparation updates.
- Manual inventory management.
- Inefficient order collection.

Campus Eats brings these operations together into a single platform designed to improve the campus dining experience for both students and vendors.

---

## Quick Access

| Portal | Link |
|---|---|
| Live Marketplace | [Explore Campus Eats](https://campus-eats-rq0s.onrender.com/products) |
| Student Login | [Buyer Portal](https://campus-eats-rq0s.onrender.com/auth/buyer/login) |
| Student Registration | [Create Buyer Account](https://campus-eats-rq0s.onrender.com/auth/buyer/register) |
| Seller Login | [Seller Portal](https://campus-eats-rq0s.onrender.com/auth/seller/login) |
| Seller Registration | [Create Seller Account](https://campus-eats-rq0s.onrender.com/auth/seller/register) |

> The website may take a little longer to load on the first visit while the hosted service starts.

---

<div align="center">

### Campus Eats

**Less Waiting. More Convenience. Better Campus Dining.**

Developed by [Shaik Abdul Farooq](https://github.com/shaikabdulfarooq)

</div>

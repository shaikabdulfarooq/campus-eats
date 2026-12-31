<div align="center">

<img src="src/main/resources/static/images/logo.png" alt="Campus Eats Logo" width="120"/>

<h1>Campus Eats</h1>

<h3>Order Ahead. Skip the Queue. Collect Your Food.</h3>

A digital campus food-ordering platform connecting students and canteen vendors through a unified marketplace.

[![Live Website](https://img.shields.io/badge/Live_Website-Campus_Eats-000000?style=for-the-badge&logo=googlechrome&logoColor=white)](https://campus-eats-rq0s.onrender.com/products)

</div>

---

## About Campus Eats

Campus Eats is an online food-ordering platform designed specifically for educational institutions. It simplifies the traditional canteen experience by allowing students to browse menus, order meals in advance, schedule pickup times and collect their food without waiting in long queues.

The platform also provides canteen vendors with a dedicated dashboard to manage food listings, inventory, incoming orders and kitchen operations.

---

## How Campus Eats Works

```text
        Browse Food Marketplace
                  │
                  ▼
          Student Registration
                  │
                  ▼
          Select Food Items
                  │
                  ▼
            Add to Cart
                  │
                  ▼
       Select Pickup Slot & Payment
                  │
                  ▼
          Stock Verification
                  │
                  ▼
          Order Confirmation
                  │
                  ▼
          Seller Receives Order
                  │
                  ▼
           Food Preparation
                  │
                  ▼
           Ready for Pickup
                  │
                  ▼
         QR / OTP Verification
                  │
                  ▼
            Order Collected
                  │
                  ▼
       Loyalty Points & Reviews
```

---

## Student Portal

The student portal provides a complete digital food-ordering experience.

### 1. Account Registration and Login

Students can create an account or sign in using their registered credentials.

Google sign-in is also available when configured.

Each student receives access to a personal account containing their shopping cart, order history, wallet, loyalty points and saved addresses.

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

This helps identify the correct order and prevents incorrect order handovers.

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

```text
          Incoming Order
                │
                ▼
             Pending
                │
        ┌───────┼────────┐
        ▼       ▼        ▼
    Rejected Confirmed Cancelled
                │
                ▼
            Preparing
                │
                ▼
         Ready for Pickup
                │
                ▼
        QR / OTP Verification
                │
                ▼
             Collected
```

Each seller manages only their own products and assigned order tickets.

### Kitchen Rush Mode

During peak hours, sellers can enable Kitchen Rush Mode.

This adds an additional 10 minutes to the relevant preparation estimate, helping students account for increased kitchen demand.

### Pickup Verification

Sellers can verify a student's unique QR token or six-digit OTP before handing over the order and recording collection.

### Combo Deals

Sellers can combine eligible food products into discounted meal bundles.

Students can discover available combo deals and add them directly to their shopping cart.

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

### Inventory Management Example

```text
          Available Stock: 10 Burgers
                      │
          ┌───────────┴───────────┐
          ▼                       ▼
     Student A               Student B
     Orders 6                Orders 6
          │                       │
          ▼                       ▼
    Checkout Success       Stock Unavailable
          │                       │
          ▼                       ▼
    Remaining Stock: 4      Adjust Quantity
```

This illustrates how checkout prevents overselling when multiple students attempt to purchase the same food item simultaneously.

---

## Multi-Vendor Ordering

Students can purchase products from different canteen vendors using a single shopping cart.

```text
              Student Shopping Cart
                        │
                        ▼
                Single Checkout
                        │
                        ▼
                   Main Order
                        │
       ┌────────────────┼────────────────┐
       ▼                ▼                ▼
   Vendor A         Vendor B         Vendor C
   Food Order       Food Order       Food Order
       │                │                │
       ▼                ▼                ▼
   Preparation      Preparation      Preparation
       │                │                │
       └────────────────┼────────────────┘
                        ▼
              Student Order Tracking
                        │
                        ▼
                  Order Collection
```

Campus Eats automatically separates the main order into vendor-specific order tickets, allowing every seller to independently manage their assigned food items.

Students can monitor individual seller order statuses from one unified order page.

---

## Key Features

| Feature | Description |
|---|---|
| Role-Based Accounts | Separate buyer and seller portals. |
| Food Marketplace | Search, browse, filter and compare food items. |
| Google Sign-In | Convenient authentication when configured. |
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
| Order History | View previously placed orders. |
| Dietary Filters | Filter vegetarian, egg and non-vegetarian dishes. |
| Low-Stock Alerts | Help sellers identify products requiring restocking. |

---

## Problems Campus Eats Addresses

| Traditional Canteen Problem | Campus Eats Solution |
|---|---|
| Long waiting queues | Advance food ordering |
| Overcrowding during breaks | Scheduled pickup slots |
| Limited time between classes | Rapid Grab and advance preparation |
| Uncertain food availability | Inventory-aware product listings |
| Simultaneous food orders | Stock-validated checkout |
| Lack of order updates | Live kitchen and order tracking |
| Manual order management | Dedicated seller dashboard |
| Incorrect order handovers | QR code and OTP verification |
| Managing multiple vendors | Unified multi-vendor marketplace |
| Manual stock monitoring | Inventory management and low-stock alerts |

---

## Benefits

### For Students

- Save valuable time during college breaks.
- Browse food items before visiting the canteen.
- Plan meals according to class schedules.
- Track food preparation progress.
- Discover available discounts and combo offers.
- Collect orders using QR or OTP verification.

### For Canteen Vendors

- Organize incoming orders efficiently.
- Manage food availability and inventory.
- Monitor revenue and customer demand.
- Prepare food according to scheduled orders.
- Reduce confusion during peak hours.
- Provide a more organized collection experience.

### For Educational Institutions

- Reduce canteen overcrowding.
- Encourage organized campus food services.
- Improve the overall student dining experience.
- Support digital transformation within the campus.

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

<h2>Campus Eats</h2>

<strong>Less Waiting. More Convenience. Better Campus Dining.</strong>

<br/>

Developed by <a href="https://github.com/shaikabdulfarooq">Shaik Abdul Farooq</a>

<br/><br/>

<a href="https://campus-eats-rq0s.onrender.com/products">
<img src="https://img.shields.io/badge/Explore_Campus_Eats-Visit_Website-000000?style=for-the-badge" alt="Visit Campus Eats"/>
</a>

</div>

# Database Schema

The system is split across three services, each with its own database: **gateway**, **order**, and **product**.
Relationships that cross service boundaries (shown dashed) are logical references only: there is no foreign key constraint between databases.

```mermaid
erDiagram
    %% ---------- Gateway service ----------
    users {
        BIGINT id PK "generated always as identity"
        VARCHAR_30 first_name
        VARCHAR_30 last_name
        VARCHAR_255 email UK
        VARCHAR_255 password
        VARCHAR_20 phone_number
        VARCHAR_20 role "ADMIN | CUSTOMER, default CUSTOMER"
        VARCHAR_20 preferred_language "ARABIC | ENGLISH | RUSSIAN | FRENCH, default ARABIC"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    address {
        BIGINT id PK "generated always as identity"
        BIGINT user_id FK
        VARCHAR_50 label "default Home"
        VARCHAR_150 street_line
        VARCHAR_30 city "ALEXANDRIA | EL_BEHEIRA | CAIRO | TANTA"
        VARCHAR_100 state
        VARCHAR_20 postal_code
        BOOLEAN default_shipping "one default per user"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    %% ---------- Order service ----------
    orders {
        UUID id PK "gen_random_uuid()"
        BIGINT version "optimistic lock, default 0"
        VARCHAR_30 order_number UK
        BIGINT user_id "logical ref to users.id"
        VARCHAR_20 status "PENDING | CONFIRMED | SHIPPED | DELIVERED | CANCELLED"
        VARCHAR_20 payment_status "PENDING | PAID | FAILED | REFUNDED"
        VARCHAR_20 payment_method "VISA | VODAFONE_CASH"
        VARCHAR_150 shipping_street_line
        VARCHAR_30 shipping_city "ALEXANDRIA | EL_BEHEIRA | CAIRO | TANTA"
        VARCHAR_100 shipping_state
        VARCHAR_20 shipping_postal_code
        NUMERIC_12_2 subtotal "check >= 0"
        NUMERIC_12_2 shipping_amount "check >= 0"
        NUMERIC_12_2 total_amount "check >= 0"
        VARCHAR_1000 notes "nullable"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    order_item {
        BIGINT id PK "generated always as identity"
        UUID order_id FK
        BIGINT variant_id "logical ref to product_variant.id"
        BIGINT product_id "logical ref to product.id"
        VARCHAR_255 product_name "snapshot"
        VARCHAR_255 sku "snapshot"
        JSONB options "snapshot, default {}"
        NUMERIC_12_2 unit_price "check >= 0"
        INT quantity "check > 0"
    }

    cart {
        BIGINT id PK "generated always as identity"
        BIGINT user_id UK "nullable, logical ref to users.id"
        VARCHAR_36 guest_id UK "nullable"
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    cart_item {
        BIGINT id PK "generated always as identity"
        BIGINT cart_id FK
        BIGINT variant_id "logical ref to product_variant.id"
        INT quantity "check 1..99"
    }

    %% ---------- Product service ----------
    product {
        BIGINT id PK "generated always as identity"
        VARCHAR_255 name
        TEXT description "nullable"
        VARCHAR_1000 short_description "nullable"
        VARCHAR_255 slug UK
        TIMESTAMPTZ created_at
        TIMESTAMPTZ updated_at
    }

    product_variant {
        BIGINT id PK "generated always as identity"
        BIGINT version "optimistic lock, default 0"
        BIGINT product_id FK
        VARCHAR_255 sku UK
        NUMERIC_12_2 price "check > 0"
        INT stock_quantity "check >= 0"
        JSONB option_values "unique with product_id"
    }

    product_image {
        BIGINT id PK "generated always as identity"
        BIGINT product_id FK
        BIGINT variant_id FK "nullable"
        VARCHAR_512 storage_key UK
        VARCHAR_100 content_type
        BIGINT size_bytes
        INT sort_order "default 0"
        BOOLEAN is_primary "one primary per product"
        TIMESTAMPTZ created_at
    }

    %% ---------- Foreign keys (same database) ----------
    users ||--o{ address : "has (cascade)"
    orders ||--|{ order_item : "contains (cascade)"
    cart ||--o{ cart_item : "contains (cascade)"
    product ||--o{ product_variant : "has (cascade)"
    product ||--o{ product_image : "has (cascade)"
    product_variant |o--o{ product_image : "optional (set null)"

    %% ---------- Logical references (cross-service, no FK) ----------
    users ||..o{ orders : "places"
    users |o..o| cart : "owns"
    product_variant ||..o{ order_item : "purchased as"
    product_variant ||..o{ cart_item : "added as"
    product ||..o{ order_item : "snapshot of"
```

## Notes

- **Cross-service references** (dotted lines) are `orders.user_id`, `cart.user_id`, `order_item.product_id`, `order_item.variant_id`, and `cart_item.variant_id`. They are enforced by application logic, not by the database.
- **Cart ownership:** a cart belongs to either a registered user or a guest, never both (`chk_cart_one_owner`).
- **Order snapshots:** `order_item` stores product name, SKU, options, and unit price at purchase time, and `orders` stores a copy of the shipping address, so history stays intact when products or addresses change.
- **Partial unique indexes:** `uq_address_one_default` (one default address per user) and `uq_product_primary_image` (one primary image per product).
  - **Variant deletion:** images of a deleted variant stay on the product (`ON DELETE SET NULL`).
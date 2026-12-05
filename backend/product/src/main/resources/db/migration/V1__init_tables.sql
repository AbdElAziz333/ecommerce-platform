CREATE TABLE product (
     id                BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
     name              VARCHAR(255) NOT NULL,
     description       TEXT,
     short_description VARCHAR(1000),
     slug              VARCHAR(255) NOT NULL UNIQUE,
     created_at        TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP,
     updated_at        TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- matches the listing order: Sort.by("createdAt", "id")
CREATE INDEX idx_product_created_at ON product (created_at, id);

CREATE TABLE product_variant (
     id             BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
     version        BIGINT         NOT NULL DEFAULT 0,
     product_id     BIGINT         NOT NULL REFERENCES product (id) ON DELETE CASCADE,
     sku            VARCHAR(255)   NOT NULL UNIQUE,
     price          NUMERIC(12, 2) NOT NULL CHECK (price > 0),
     stock_quantity INT            NOT NULL CHECK (stock_quantity >= 0),
     option_values  JSONB          NOT NULL DEFAULT '{}',
    -- no two variants of a product share a combination (its index also serves lookups by product_id)
     CONSTRAINT uq_product_variant_combination UNIQUE (product_id, option_values)
);

CREATE TABLE product_image (
   id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
   product_id   BIGINT       NOT NULL REFERENCES product (id) ON DELETE CASCADE,
-- a deleted variant's images become product-level images
   variant_id   BIGINT       REFERENCES product_variant (id) ON DELETE SET NULL,
   storage_key  VARCHAR(512) NOT NULL UNIQUE,
   content_type VARCHAR(100) NOT NULL,
   size_bytes   BIGINT       NOT NULL,
   sort_order   INT          NOT NULL DEFAULT 0,
   is_primary   BOOLEAN      NOT NULL DEFAULT FALSE,
   created_at   TIMESTAMPTZ  NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_product_image_product_id ON product_image (product_id, sort_order);

-- at most one primary image per product
CREATE UNIQUE INDEX uq_product_primary_image ON product_image (product_id) WHERE is_primary;
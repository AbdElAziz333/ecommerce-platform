```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant VR as ProductVariantRepository

    Admin->>AC: POST /admin/products/{id}/variants (sku, price, stock, optionValues)
    AC->>PS: addVariant(id, request)
    PS->>PR: findById(id)
    PR-->>PS: Product or empty

    break product not found
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Product not found
    end

    PS->>PS: validateCombinationsWith(product, no replaced variant, optionValues)
    Note over PS: The other variants plus the new one must use the<br/>same option names and be unique

    break options differ or the combination already exists
        PS-->>AC: ApiException.badRequest
        AC-->>Admin: 400 All variants must use the same options / Duplicate variant combination
    end

    PS->>VR: findExistingSkus(List of sku)
    VR-->>PS: SKUs already in use

    break SKU already exists
        PS-->>AC: ApiException.conflict
        AC-->>Admin: 409 SKU already exists
    end

    PS->>PS: product.addVariant(entity)
    PS->>PR: flush()
    Note over PS,PR: Assigns the new variant's id so the response contains it
    PS-->>AC: ProductDto
    AC-->>Admin: 201 ProductDto
```
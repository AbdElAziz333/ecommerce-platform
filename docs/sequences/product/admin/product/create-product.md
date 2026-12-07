```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant VR as ProductVariantRepository
    participant PR as ProductRepository

    Admin->>AC: POST /admin/products (name, descriptions, variants)
    AC->>PS: createProduct(request)
    PS->>PS: validateCombinations(option values of all variants)

    break variants use different option names or share a combination
        PS-->>AC: ApiException.badRequest
        AC-->>Admin: 400 All variants must use the same options / Duplicate variant combination
    end

    PS->>PS: validateNewSkus(skus)

    break the same SKU appears twice in the request
        PS-->>AC: ApiException.conflict
        AC-->>Admin: 409 Duplicate SKU in request
    end

    PS->>VR: findExistingSkus(skus)
    VR-->>PS: SKUs already in use

    break some SKU already exists
        PS-->>AC: ApiException.conflict
        AC-->>Admin: 409 SKU already exists
    end

    PS->>PS: new Product(Slugs.from(name), name, description, shortDescription)
    PS->>PS: product.addVariant(entity) for each variant
    PS->>PR: save(product)
    PR-->>PS: saved Product
    Note over PS,VR: The UNIQUE constraint on SKU is the safety net<br/>for concurrent requests
    PS-->>AC: ProductDto.from(product)
    AC-->>Admin: 201 ProductDto
```
```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant VR as ProductVariantRepository

    Admin->>AC: PATCH /admin/products/{id}/variants/{variantId} (sku, price, stock, optionValues)
    AC->>PS: updateVariant(id, variantId, request)
    PS->>PR: findById(id)
    PR-->>PS: Product or empty

    break product not found
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Product not found
    end

    PS->>PS: findVariant(product, variantId)

    break variant does not belong to the product
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Variant not found
    end

    opt sku provided
        PS->>VR: existsBySkuAndIdNot(sku, variantId)
        VR-->>PS: exists

        break SKU used by another variant
            PS-->>AC: ApiException.conflict
            AC-->>Admin: 409 SKU already exists
        end
    end

    opt optionValues provided
        PS->>PS: validateCombinationsWith(product, variantId, optionValues)

        break options differ or the combination already exists
            PS-->>AC: ApiException.badRequest
            AC-->>Admin: 400 All variants must use the same options / Duplicate variant combination
        end
    end

    PS->>PS: variant.update(sku, price, stockQuantity, optionValues)
    Note over PS: Changes are flushed when the transaction commits
    PS-->>AC: ProductDto
    AC-->>Admin: 200 ProductDto
```
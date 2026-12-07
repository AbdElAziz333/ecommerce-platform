```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant PIS as ProductImageService
    participant ST as ImageStorage

    Admin->>AC: DELETE /admin/products/{id}/variants/{variantId}
    AC->>PS: deleteVariant(id, variantId)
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

    break it is the product's only variant
        PS-->>AC: ApiException.badRequest
        AC-->>Admin: 400 A product must keep at least one variant
    end

    PS->>PS: collect the variant's images, whether one is primary, and their storage keys
    PS->>PS: product.removeVariant(variant)
    PS->>PS: remove the variant's images from the product (orphanRemoval deletes the rows)
    PS->>PR: flush()
    Note over PS,PR: The DELETEs run first because only one primary<br/>image is allowed per product

    opt a removed image was the primary one
        PS->>PS: promote the first remaining image (by sort order) to primary
    end

    PS->>PIS: deleteFilesAfterCommit(keys)
    PS-->>AC: void
    Note over PS,PIS: Transaction commits

    loop each key
        PIS->>ST: delete(key)
    end

    AC-->>Admin: 204 No Content
```
```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant ST as ImageStorage

    Admin->>AC: GET /admin/products/{id}
    AC->>PS: getProductById(id)
    PS->>PR: findById(id)
    PR-->>PS: Product or empty

    alt not found
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Product not found
    else found
        loop each product image
            PS->>ST: urlFor(storageKey)
            ST-->>PS: public image URL
        end

        PS-->>AC: ProductDto
        AC-->>Admin: 200 ProductDto
    end
```
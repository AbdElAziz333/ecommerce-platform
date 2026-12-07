```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository

    Admin->>AC: PATCH /admin/products/{id} (name, descriptions)
    AC->>PS: updateProduct(id, request)
    PS->>PR: findById(id)
    PR-->>PS: Product or empty

    alt not found
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Product not found
    else found
        PS->>PS: product.update(name, description, shortDescription)
        Note over PS: Changes are flushed when the transaction commits
        PS-->>AC: ProductDto
        AC-->>Admin: 200 ProductDto
    end
```
```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminProductController
    participant PS as ProductService
    participant PR as ProductRepository
    participant PIS as ProductImageService
    participant ST as ImageStorage

    Admin->>AC: DELETE /admin/products/{id}
    AC->>PS: deleteProduct(id)
    PS->>PR: findById(id)
    PR-->>PS: Product or empty

    alt not found
        PS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Product not found
    else found
        PS->>PS: collect the storage keys of all product images
        PS->>PR: delete(product)
        Note over PS,PR: Variants and images are removed with the product<br/>(ON DELETE CASCADE)
        PS->>PIS: deleteFilesAfterCommit(keys)
        Note over PIS: If there are keys, registers a callback that<br/>runs only when the transaction commits
        PS-->>AC: void
        Note over PS,PIS: Transaction commits

        loop each key
            PIS->>ST: delete(key)
        end

        Note over PIS,ST: A failed file delete is only logged as a warning
        AC-->>Admin: 204 No Content
    end
```
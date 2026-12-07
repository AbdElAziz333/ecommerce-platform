```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant IC as AdminProductImageController
    participant PIS as ProductImageService
    participant IR as ProductImageRepository
    participant ST as ImageStorage

    Admin->>IC: DELETE /admin/products/{productId}/images/{imageId}
    IC->>PIS: delete(productId, imageId)
    PIS->>IR: findByIdAndProductId(imageId, productId)
    IR-->>PIS: ProductImage or empty

    alt not found
        PIS-->>IC: ApiException.notFound
        IC-->>Admin: 404 Image not found
    else found
        PIS->>IR: delete(image)
        PIS->>IR: flush()

        opt deleted image was the primary one
            PIS->>IR: findFirstByProductIdOrderBySortOrderAsc(productId)
            IR-->>PIS: first remaining image or empty
            PIS->>PIS: promote it with setPrimary(true)
        end

        PIS->>PIS: deleteFilesAfterCommit(List of storageKey)
        PIS-->>IC: void
        Note over PIS,IC: Transaction commits
        PIS->>ST: delete(storageKey)
        Note over PIS,ST: A failed file delete is only logged as a warning
        IC-->>Admin: 204 No Content
    end
```
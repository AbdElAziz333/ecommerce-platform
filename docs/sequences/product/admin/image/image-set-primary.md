```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant IC as AdminProductImageController
    participant PIS as ProductImageService
    participant IR as ProductImageRepository

    Admin->>IC: PATCH /admin/products/{productId}/images/{imageId}/primary
    IC->>PIS: setPrimary(productId, imageId)
    PIS->>IR: findByIdAndProductId(imageId, productId)
    IR-->>PIS: ProductImage or empty

    alt not found
        PIS-->>IC: ApiException.notFound
        IC-->>Admin: 404 Image not found
    else found
        alt image is not primary yet
            PIS->>IR: findByProductIdAndPrimaryTrue(productId)
            IR-->>PIS: current primary or empty
            PIS->>PIS: current.setPrimary(false)
            PIS->>IR: flush()
            Note over PIS,IR: The old primary is cleared first because only<br/>one primary image is allowed per product
            PIS->>PIS: target.setPrimary(true)
        else already primary
            Note over PIS: Nothing to change
        end

        PIS-->>IC: ImageDto.from(target, urlFor)
        IC-->>Admin: 200 ImageDto
    end
```
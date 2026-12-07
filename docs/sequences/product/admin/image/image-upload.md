```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant IC as AdminProductImageController
    participant PIS as ProductImageService
    participant PR as ProductRepository
    participant IR as ProductImageRepository
    participant ST as ImageStorage

    Admin->>IC: POST /admin/products/{productId}/images (multipart file, optional variantId)
    IC->>PIS: upload(productId, variantId, file)
    PIS->>PR: findById(productId)
    PR-->>PIS: Product or empty

    break product not found
        PIS-->>IC: ApiException.notFound
        IC-->>Admin: 404 Product not found
    end

    break variantId given but not a variant of this product
        PIS-->>IC: ApiException.badRequest
        IC-->>Admin: 400 Variant does not belong to this product
    end

    break file is empty or larger than 5 MB
        PIS-->>IC: ApiException.badRequest
        IC-->>Admin: 400 File must be between 1 byte and 5 MB
    end

    PIS->>IR: countByProductId(productId)
    IR-->>PIS: count

    break count is 10 or more
        PIS-->>IC: ApiException.badRequest
        IC-->>Admin: 400 Image limit reached (10)
    end

    PIS->>PIS: read the file bytes
    PIS->>PIS: detectType(bytes) from the first bytes (JPEG, PNG, WebP)

    break type not supported
        PIS-->>IC: ApiException.badRequest
        IC-->>Admin: 400 Only JPEG, PNG and WebP are supported
    end

    PIS->>PIS: validateDecodable(bytes)
    Note over PIS: Finds an image reader, checks width and height<br/>are at most 6000 px, then fully decodes the image

    break unreadable, too large in pixels, or corrupt
        PIS-->>IC: ApiException.badRequest
        IC-->>Admin: 400 Unreadable image / Image dimensions exceed 6000px / Corrupt image
    end

    PIS->>PIS: key = products/{productId}/{random UUID}.{ext}
    PIS->>ST: store(key, bytes, contentType)
    PIS->>PIS: register callback: delete the stored file if the transaction rolls back
    PIS->>IR: findMaxSortOrder(productId)
    IR-->>PIS: max sort order
    PIS->>IR: save(new ProductImage(...), sortOrder = max + 1, primary only if it is the first image)
    IR-->>PIS: saved ProductImage

    alt transaction commits
        PIS-->>IC: ImageDto.from(image, urlFor)
        IC-->>Admin: 201 ImageDto
    else transaction rolls back
        PIS->>ST: delete(key)
        Note over PIS,ST: A failed file delete is only logged as a warning
        IC-->>Admin: error response
    end
```
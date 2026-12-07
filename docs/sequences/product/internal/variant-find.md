```mermaid
sequenceDiagram
    autonumber
    participant OSvc as Order Service
    participant IC as InternalVariantController
    participant IV as InventoryService
    participant VR as ProductVariantRepository
    participant ST as ImageStorage

    OSvc->>IC: GET /internal/variants?ids=1,2,3
    IC->>IV: find(ids)
    IV->>VR: findAllByIdIn(ids)
    VR-->>IV: List of ProductVariant
    Note over IV,VR: Unknown ids are simply missing from the result

    loop each variant
        IV->>IV: pick the variant's own image, else the product's primary image

        opt an image was found
            IV->>ST: urlFor(storageKey)
            ST-->>IV: image URL
        end
    end

    IV-->>IC: List of VariantInfo
    IC-->>OSvc: 200 List of VariantInfo (plain list, not wrapped in ApiResponse)
```
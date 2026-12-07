```mermaid
sequenceDiagram
    autonumber
    participant OSvc as Order Service
    participant IC as InternalVariantController
    participant IV as InventoryService
    participant VR as ProductVariantRepository

    OSvc->>IC: POST /internal/variants/release (list of variantId, quantity)
    IC->>IV: release(changes)
    IV->>IV: sort the changes by variantId

    loop each change
        IV->>VR: incrementStock(variantId, quantity)
    end

    IV-->>IC: void (transaction commits)
    IC-->>OSvc: 204 No Content
    Note over IV,VR: The number of updated rows is not checked,<br/>so an unknown variantId is silently ignored
```
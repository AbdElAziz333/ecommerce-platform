```mermaid
sequenceDiagram
    autonumber
    participant OSvc as Order Service
    participant IC as InternalVariantController
    participant IV as InventoryService
    participant VR as ProductVariantRepository

    OSvc->>IC: POST /internal/variants/reserve (list of variantId, quantity)
    IC->>IV: reserve(changes)
    IV->>IV: sort the changes by variantId
    Note over IV: A consistent order avoids deadlocks between<br/>concurrent reservations

    loop each change
        IV->>VR: decrementStock(variantId, quantity)
        VR-->>IV: number of rows updated

        break no row updated (insufficient stock)
            IV-->>IC: ApiException.conflict
            Note over IV,VR: All-or-nothing: the exception rolls back<br/>every decrement made so far
            IC-->>OSvc: 409 Insufficient stock for variant
        end
    end

    IV-->>IC: void (transaction commits)
    IC-->>OSvc: 204 No Content
```
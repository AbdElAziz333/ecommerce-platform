```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant TX as TransactionTemplate
    participant CR as CartRepository
    participant PS as Product Service

    Client->>CC: PATCH /cart/items/{variantId} (quantity)
    CC->>CS: updateQuantity(owner, variantId, quantity)
    CS->>TX: execute(require cart, then setQuantity)
    TX->>CR: findByUserId or findByGuestId
    CR-->>TX: Cart or empty

    alt no cart
        TX-->>CC: ApiException.notFound (rolled back)
        CC-->>Client: 404 Cart not found
    else cart found
        TX->>TX: cart.setQuantity(variantId, quantity)
        TX-->>CS: Cart (committed)
        CS->>PS: variantsById(all cart variant ids)
        PS-->>CS: Map of variantId to VariantInfo
        CS-->>CC: CartDto.of(CartItemDto per item)
        CC-->>Client: 200 CartDto
    end
```
```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant TX as TransactionTemplate
    participant CR as CartRepository
    participant PS as Product Service

    Client->>CC: DELETE /cart/items/{variantId}
    CC->>CS: removeItem(owner, variantId)
    CS->>TX: execute(require cart, then removeItem)
    TX->>CR: findByUserId or findByGuestId
    CR-->>TX: Cart or empty

    alt no cart
        TX-->>CC: ApiException.notFound (rolled back)
        CC-->>Client: 404 Cart not found
    else cart found
        TX->>TX: cart.removeItem(variantId)
        TX-->>CS: Cart (committed)
        CS->>PS: variantsById(remaining cart variant ids)
        PS-->>CS: Map of variantId to VariantInfo
        CS-->>CC: CartDto.of(CartItemDto per item)
        CC-->>Client: 200 CartDto
    end
```
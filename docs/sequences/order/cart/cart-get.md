```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant CR as CartRepository
    participant PS as Product Service

    Client->>CC: GET /cart (user id or guest id)
    CC->>CS: getCart(owner)

    alt owner is a logged-in user
        CS->>CR: findByUserId(userId)
    else guest
        CS->>CR: findByGuestId(guestId)
    end

    CR-->>CS: Cart (items loaded eagerly) or empty

    alt no cart
        CS-->>CC: CartDto.EMPTY
    else cart found
        CS->>PS: variantsById(cart variant ids)
        PS-->>CS: Map of variantId to VariantInfo
        Note over CS: Items whose variant no longer exists<br/>are left out of the response
        CS-->>CC: CartDto.of(CartItemDto per remaining item)
    end

    CC-->>Client: 200 CartDto
```
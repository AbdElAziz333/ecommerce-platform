```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant TX as TransactionTemplate
    participant CR as CartRepository
    participant PS as Product Service

    Client->>CC: POST /cart/merge (user id and guest id)
    CC->>CS: mergeGuestCart(owner)

    alt owner is not a logged-in user
        CS-->>CC: ApiException.unauthorized
        CC-->>Client: 401 Log in to merge your cart
    else no guest id
        CS->>CS: getCart(owner)
        CS-->>CC: CartDto of the user's cart
        CC-->>Client: 200 CartDto
    else user with guest id
        CS->>TX: execute(merge)
        TX->>CR: findByGuestId(guestId)
        CR-->>TX: guest Cart or empty
        TX->>CR: findByUserId(userId)
        CR-->>TX: user Cart or empty

        alt no guest cart
            Note over TX: Result is the user's cart (may be null)
        else guest cart but no user cart
            TX->>TX: guest.claimFor(userId)
            Note over TX: The guest cart becomes the user's cart
        else both carts exist
            TX->>TX: mine.mergeFrom(guest)
            TX->>CR: delete(guest)
        end

        TX-->>CS: merged Cart or null (committed)

        alt merged is null
            CS-->>CC: CartDto.EMPTY
        else merged cart exists
            CS->>PS: variantsById(all cart variant ids)
            PS-->>CS: Map of variantId to VariantInfo
            CS-->>CC: CartDto.of(CartItemDto per item)
        end

        CC-->>Client: 200 CartDto
    end
```
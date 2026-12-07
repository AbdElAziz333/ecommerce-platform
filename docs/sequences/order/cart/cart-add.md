```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant PS as Product Service
    participant TX as TransactionTemplate
    participant CR as CartRepository

    Client->>CC: POST /cart/items (variantId, quantity)
    CC->>CS: addItem(owner, request)
    CS->>PS: variantsById(List of variantId)
    PS-->>CS: Map of variantId to VariantInfo

    alt variant not found
        CS-->>CC: ApiException.notFound
        CC-->>Client: 404 Product variant not found
    else variant has no stock
        CS-->>CC: ApiException.conflict
        CC-->>Client: 409 Item is out of stock
    else variant available
        CS->>TX: execute(find or create cart, then addItem)
        TX->>CR: findByUserId or findByGuestId
        CR-->>TX: Cart or empty

        opt no cart yet
            TX->>CR: save(Cart.forUser or Cart.forGuest)
            CR-->>TX: new Cart
        end

        TX->>TX: cart.addItem(variantId, quantity)
        TX-->>CS: Cart (committed)
        CS->>PS: variantsById(all cart variant ids)
        PS-->>CS: Map of variantId to VariantInfo
        CS-->>CC: CartDto.of(CartItemDto per item)
        CC-->>Client: 200 CartDto
    end
```
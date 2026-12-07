```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant CC as CartController
    participant CS as CartService
    participant CR as CartRepository

    Client->>CC: GET /cart/count (user id or guest id)
    CC->>CS: getItemCount(owner)

    alt owner is a logged-in user
        CS->>CR: findByUserId(userId)
    else guest
        CS->>CR: findByGuestId(guestId)
    end

    CR-->>CS: Cart or empty
    CS-->>CC: cart.itemCount() or 0 if no cart
    CC-->>Client: 200 count
    Note over CS,CR: No call to the product service
```
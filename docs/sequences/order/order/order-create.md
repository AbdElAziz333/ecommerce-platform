```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant OC as OrderController
    participant OS as OrderService
    participant TX as TransactionTemplate
    participant CR as CartRepository
    participant OR as OrderRepository
    participant PS as Product Service
 
    Client->>OC: POST /orders (shippingAddress, paymentMethod, notes)
    OC->>OS: createOrder(userId, request)
    OS->>OS: reserved = empty list
    OS->>TX: execute(place)
    TX->>CR: findForUpdateByUserId(userId)
    Note over TX,CR: Locks the cart row so two checkouts<br/>cannot run at the same time
    CR-->>TX: Cart or empty
 
    alt cart missing or has no items
        TX-->>OC: ApiException.badRequest (rolled back)
        OC-->>Client: 400 Your cart is empty
    else cart has items
        TX->>PS: variantsById(cart variant ids)
        PS-->>TX: Map of variantId to VariantInfo
 
        alt a variant no longer exists
            TX-->>OC: ApiException.badRequest (rolled back)
            OC-->>Client: 400 Some items in your cart are no longer available
        else all variants found
            TX->>TX: OrderItem.snapshot(variant, quantity) for each item
            TX->>PS: reserve(stock changes)
 
            alt stock conflict (Feign 409)
                PS-->>TX: 409 Conflict
                TX-->>OC: ApiException.conflict (rolled back)
                OC-->>Client: 409 Some items are out of stock
                Note over TX,PS: Nothing was added to reserved,<br/>so there is nothing to release
            else stock reserved
                PS-->>TX: OK
                TX->>TX: reserved.addAll(changes)
                TX->>OR: save(Order.place(userId, address, paymentMethod, shippingFee, notes, items))
                OR-->>TX: saved Order
                TX->>TX: cart.clear()
 
                alt save or commit fails
                    TX-->>OS: RuntimeException (rolled back)
                    OS->>PS: release(reserved)
                    Note over OS,PS: If the release fails it is only logged<br/>for manual reconciliation
                    OS-->>OC: original exception rethrown
                    OC-->>Client: error response
                else commit succeeds
                    TX-->>OS: Order
                    OS-->>OC: OrderDto.from(order)
                    OC-->>Client: 201 OrderDto
                end
            end
        end
    end
```
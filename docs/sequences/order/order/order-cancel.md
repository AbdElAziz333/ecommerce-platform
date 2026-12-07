```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant OC as OrderController
    participant OS as OrderService
    participant TX as TransactionTemplate
    participant OR as OrderRepository
    participant PS as Product Service

    Client->>OC: POST /orders/{id}/cancel (User-Id header)
    OC->>OS: cancelOrder(userId, id)
    OS->>TX: execute(lookup, then changeStatus CANCELLED)
    TX->>OR: findByIdAndUserId(id, userId)
    OR-->>TX: Order or empty

    alt not found or owned by another user
        TX-->>OC: ApiException.notFound (rolled back)
        OC-->>Client: 404 Order not found
    else owned by caller
        TX->>TX: order.changeStatus(CANCELLED)
        Note over TX: Validates the transition.<br/>@Version makes concurrent changes fail

        alt transition not allowed or concurrent update
            TX-->>OC: exception (rolled back)
            OC-->>Client: error response
        else status changed
            TX-->>OS: Order (committed)
            OS->>PS: release(stock changes of the order items)

            opt release fails
                Note over OS,PS: Logged for manual reconciliation,<br/>the request still succeeds
            end

            OS-->>OC: OrderDto.from(order)
            OC-->>Client: 200 OrderDto
        end
    end
```
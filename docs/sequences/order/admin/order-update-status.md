```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminOrderController
    participant OS as OrderService
    participant TX as TransactionTemplate
    participant OR as OrderRepository
    participant PS as Product Service

    Admin->>AC: PATCH /admin/orders/{id}/status (status)
    AC->>OS: updateStatus(id, next)
    OS->>TX: execute(lookup, then changeStatus next)
    TX->>OR: findById(id)
    OR-->>TX: Order or empty

    alt not found
        TX-->>AC: ApiException.notFound (rolled back)
        AC-->>Admin: 404 Order not found
    else found
        TX->>TX: order.changeStatus(next)
        Note over TX: Validates the transition.<br/>@Version makes concurrent changes fail

        alt transition not allowed or concurrent update
            TX-->>AC: exception (rolled back)
            AC-->>Admin: error response
        else status changed
            TX-->>OS: Order (committed)

            opt next status is CANCELLED
                OS->>PS: release(stock changes of the order items)
                Note over OS,PS: Runs once per order because of the<br/>transition rules. Failures are only logged
            end

            OS-->>AC: OrderDto.from(order)
            AC-->>Admin: 200 OrderDto
        end
    end
```
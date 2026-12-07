```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminOrderController
    participant OS as OrderService
    participant OR as OrderRepository

    Admin->>AC: GET /admin/orders/{id}
    AC->>OS: getOrder(id)
    OS->>OR: findById(id)
    OR-->>OS: Order or empty

    alt not found
        OS-->>AC: ApiException.notFound
        AC-->>Admin: 404 Order not found
    else found
        OS-->>AC: OrderDto.from(order)
        AC-->>Admin: 200 OrderDto
    end
```
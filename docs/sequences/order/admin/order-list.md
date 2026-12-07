```mermaid
sequenceDiagram
    autonumber
    actor Admin
    participant AC as AdminOrderController
    participant OS as OrderService
    participant OR as OrderRepository

    Admin->>AC: GET /admin/orders?status=...&page=0
    AC->>OS: getAllOrders(status, page)

    alt status is null
        OS->>OR: findAll(PageRequest(page, 20, createdAt DESC))
    else status given
        OS->>OR: findByStatus(status, PageRequest(page, 20, createdAt DESC))
    end

    OR-->>OS: Page of Order
    OS-->>AC: List of OrderSummaryDto
    AC-->>Admin: 200 List of OrderSummaryDto
```
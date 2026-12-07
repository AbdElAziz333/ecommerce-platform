```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant OC as OrderController
    participant OS as OrderService
    participant OR as OrderRepository

    Client->>OC: GET /orders?page=0 (User-Id header)
    OC->>OS: getMyOrders(userId, page)
    OS->>OR: findByUserId(userId, PageRequest(page, 20, createdAt DESC))
    OR-->>OS: Page of Order
    OS-->>OC: List of OrderSummaryDto
    OC-->>Client: 200 List of OrderSummaryDto
```
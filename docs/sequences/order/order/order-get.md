```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant OC as OrderController
    participant OS as OrderService
    participant OR as OrderRepository
 
    Client->>OC: GET /orders/{id} (User-Id header)
    OC->>OS: getMyOrder(userId, id)
    OS->>OR: findByIdAndUserId(id, userId)
    OR-->>OS: Order or empty
 
    alt not found or owned by another user
        OS-->>OC: ApiException.notFound
        OC-->>Client: 404 Order not found
    else owned by caller
        OS-->>OC: OrderDto.from(order)
        OC-->>Client: 200 OrderDto
    end
```
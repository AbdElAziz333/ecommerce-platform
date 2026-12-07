```mermaid
flowchart LR
    Client --> Gateway

    Gateway -->|REST| Product
    Gateway -->|REST| Order
    Gateway --> PostgreSQL[(PostgreSQL<br/>users, address)]

    Product --> PostgreSQL2[(PostgreSQL<br/>products)]
    
    Order --> PostgreSQL3[(PostgreSQL<br/>orders, order_item, cart, cart_item)]
```
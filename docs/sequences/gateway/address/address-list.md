```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AddressController
    participant AS as AddressService
    participant AR as AddressRepository
 
    Client->>AC: GET /addresses
    AC->>AS: getAddresses(userId)
    AS->>AR: findAllByUserIdOrderByDefaultShippingDescCreatedAtAsc(userId)
    AR-->>AS: List of Address (default first, then oldest first)
    AS-->>AC: List of AddressDto
    AC-->>Client: 200 List of AddressDto
```
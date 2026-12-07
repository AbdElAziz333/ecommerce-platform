```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AddressController
    participant AS as AddressService
    participant AR as AddressRepository
 
    Client->>AC: GET /addresses/{addressId}
    AC->>AS: getAddressById(userId, addressId)
    AS->>AR: findByIdAndUserId(addressId, userId)
    AR-->>AS: Address or empty
 
    alt not found or owned by another user
        AS-->>AC: ApiException.notFound
        AC-->>Client: 404 Address not found
    else owned by caller
        AS-->>AC: AddressDto.from(address)
        AC-->>Client: 200 AddressDto
    end
```
```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AddressController
    participant AS as AddressService
    participant AR as AddressRepository

    Client->>AC: DELETE /addresses/{addressId}
    AC->>AS: deleteAddress(userId, addressId)
    AS->>AR: findByIdAndUserId(addressId, userId)
    AR-->>AS: Address or empty

    alt not found or owned by another user
        AS-->>AC: ApiException.notFound
        AC-->>Client: 404 Address not found
    else owned by caller
        AS->>AR: delete(address)

        opt deleted address was the default
            AS->>AR: findFirstByUserIdAndIdNotOrderByCreatedAtAsc(userId, addressId)
            AR-->>AS: oldest remaining Address or empty
            AS->>AS: promote it with markDefault()
        end

        AS-->>AC: void
        AC-->>Client: 204 No Content
    end
```
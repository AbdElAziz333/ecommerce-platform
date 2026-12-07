```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AddressController
    participant AS as AddressService
    participant AR as AddressRepository

    Client->>AC: PATCH /addresses/{addressId} (fields, optional defaultShipping)
    AC->>AS: updateAddress(userId, addressId, request)
    AS->>AR: findByIdAndUserId(addressId, userId)
    AR-->>AS: Address or empty

    alt not found or owned by another user
        AS-->>AC: ApiException.notFound
        AC-->>Client: 404 Address not found
    else owned by caller
        AS->>AS: address.update(label, street, city, state, postal code)

        opt defaultShipping == true
            AS->>AR: clearOtherDefaults(userId, addressId)
            AS->>AS: address.markDefault()
        end

        Note over AS: PATCH can only make an address the default.<br/>To change the default, set another address to true
        AS-->>AC: AddressDto.from(address)
        AC-->>Client: 200 AddressDto
    end
```
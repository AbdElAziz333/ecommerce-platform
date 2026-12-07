```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AddressController
    participant AS as AddressService
    participant AR as AddressRepository
    participant UR as UserRepository

    Client->>AC: POST /addresses (label, street, city, state, postal code, defaultShipping)
    AC->>AS: createAddress(userId, request)
    AS->>AR: countByUserId(userId)
    AR-->>AS: count

    alt count is 10 or more
        AS-->>AC: ApiException.badRequest
        AC-->>Client: 400 Maximum of 10 addresses reached
    else under the limit
        Note over AS: makeDefault = request.defaultShipping OR count == 0<br/>(the first address is always the default)

        opt makeDefault
            AS->>AR: clearDefaultShipping(userId)
        end

        AS->>UR: getReferenceById(userId)
        UR-->>AS: User reference (no query)
        AS->>AR: save(new Address(user, ..., makeDefault))
        AR-->>AS: saved Address
        AS-->>AC: AddressDto.from(address)
        AC-->>Client: 201 AddressDto
    end
```
```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant UC as UserController
    participant US as UserService
    participant UR as UserRepository

    Client->>UC: GET /users/current
    UC->>US: getUser(userId)
    US->>UR: findById(userId)
    UR-->>US: User or empty

    alt user not found
        US-->>UC: ApiException.notFound
        UC-->>Client: 404 User not found
    else user found
        US-->>UC: UserDto.from(user)
        UC-->>Client: 200 UserDto
    end
```
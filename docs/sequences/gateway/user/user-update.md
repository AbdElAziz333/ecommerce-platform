```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant UC as UserController
    participant US as UserService
    participant UR as UserRepository
    participant DB as Database

    Client->>UC: PATCH /users/current (firstName, lastName, phone, language)
    UC->>US: updateUser(userId, request)
    activate US
    US->>UR: findById(userId)
    UR-->>US: User or empty

    alt user not found
        US-->>UC: ApiException.notFound
        UC-->>Client: 404 User not found
    else user found
        US->>US: user.updateProfile(...)
        US->>DB: UPDATE users (flushed when the transaction commits)
        US-->>UC: UserDto.from(user)
        deactivate US
        UC-->>Client: 200 UserDto
    end
```
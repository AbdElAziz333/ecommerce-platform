```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant UC as UserController
    participant US as UserService
    participant UR as UserRepository
    participant DB as Database
    participant RT as RefreshTokenRepository
    participant CS as AuthCookieService
 
    Client->>UC: DELETE /users/current
    UC->>US: deleteUser(userId)
    US->>UR: findById(userId)
    UR-->>US: User or empty
 
    alt user not found
        US-->>UC: ApiException.notFound
        UC-->>Client: 404 User not found
    else user is admin
        US-->>UC: ApiException.badRequest
        UC-->>Client: 400 The admin account cannot be deleted
    else regular user
        US->>UR: delete(user)
        UR->>DB: DELETE FROM users
        Note over UR,DB: Addresses are removed by ON DELETE CASCADE
        US->>RT: deleteAllForUser(userId)
        US-->>UC: void
        UC->>CS: signedOut()
        CS-->>UC: 204 + expired cookies (Max-Age 0)
        UC-->>Client: 204 No Content + cookies cleared
    end
```
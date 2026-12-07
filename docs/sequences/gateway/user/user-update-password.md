```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant UC as UserController
    participant US as UserService
    participant UR as UserRepository
    participant PE as PasswordEncoder
    participant RT as RefreshTokenRepository
    participant AS as AuthService
    participant CS as AuthCookieService

    Client->>UC: PUT /users/current/password (currentPassword, newPassword)
    UC->>US: changePassword(userId, request)
    US->>UR: findById(userId)
    UR-->>US: User or empty

    alt user not found
        US-->>UC: ApiException.notFound
        UC-->>Client: 404 User not found
    else user found
        US->>PE: matches(currentPassword, user hash)
        PE-->>US: result

        alt current password wrong
            US-->>UC: ApiException.badRequest
            UC-->>Client: 400 Current password is incorrect
            Note over UC,Client: 400 on purpose, a 401 would make<br/>the frontend think the session expired
        else current password correct
            US->>PE: matches(newPassword, user hash)
            PE-->>US: result

            alt new password same as current
                US-->>UC: ApiException.badRequest
                UC-->>Client: 400 New password must be different
            else new password different
                US->>PE: encode(newPassword)
                PE-->>US: new hash
                US->>US: user.changePassword(hash)
                US->>RT: deleteAllForUser(userId)
                Note over US,RT: Signs the user out on every device
                US-->>UC: void (transaction commits)
                UC->>AS: startSession(userId)
                AS->>UR: findById(userId)
                AS->>RT: save(userId, new jti)
                AS-->>UC: AuthTokens (new access + refresh)
                UC->>CS: signedIn(tokens)
                CS-->>UC: 204 + Set-Cookie (access, refresh)
                UC-->>Client: 204 No Content + new cookies
                Note over UC,Client: This device is re-signed in,<br/>all other devices must log in again
            end
        end
    end
```
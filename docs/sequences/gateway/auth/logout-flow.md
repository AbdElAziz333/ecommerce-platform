```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AuthController
    participant CS as AuthCookieService
    participant AS as AuthService
    participant JS as JwtService
    participant RT as RefreshTokenRepository

    Client->>AC: POST /logout (refresh cookie)
    AC->>CS: readRefreshToken(request)
    CS-->>AC: token or null
    AC->>AS: logout(token)
    AS->>JS: parseRefreshToken(token)
    JS-->>AS: Claims or empty

    opt token is a valid refresh token
        AS->>RT: consume(jti)
    end

    AS-->>AC: void
    AC->>CS: signedOut()
    CS-->>AC: 204 + expired cookies (Max-Age 0)
    AC-->>Client: 204 No Content + cookies cleared
    Note over Client,AC: Always succeeds, even without a valid token
```
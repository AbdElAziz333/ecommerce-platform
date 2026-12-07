```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AuthController
    participant AS as AuthService
    participant UR as UserRepository
    participant PE as PasswordEncoder
    participant JS as JwtService
    participant RT as RefreshTokenRepository
    participant CS as AuthCookieService

    Client->>AC: POST /signup (names, email, password, phone)
    AC->>AS: signup(request)
    AS->>UR: existsByEmail(normalizeEmail(email))
    UR-->>AS: exists

    alt email already registered
        AS-->>AC: ApiException.conflict
        AC-->>Client: 409 User already exists with provided email
    else email available
        AS->>PE: encode(password)
        PE-->>AS: hash
        AS->>UR: save(User.register(...))
        UR-->>AS: saved User
        AS->>JS: generateRefreshToken(userId, new jti)
        AS->>RT: save(userId, jti)
        AS->>JS: generateAccessToken(userId, role)
        AS-->>AC: AuthSession (UserDto, AuthTokens)
        AC->>CS: authHeaders(tokens)
        CS-->>AC: Set-Cookie headers (access, refresh)
        AC-->>Client: 201 UserDto + auth cookies
    end
```
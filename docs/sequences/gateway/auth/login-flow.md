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

    Client->>AC: POST /login (email, password)
    AC->>AS: login(request)
    AS->>UR: findByEmail(normalizeEmail(email))
    UR-->>AS: User or empty
    AS->>PE: matches(password, user hash or dummyHash)
    Note over AS,PE: Unknown emails still pay for one BCrypt check<br/>so timing does not reveal who is registered
    PE-->>AS: matches

    alt user not found or password mismatch
        AS-->>AC: ApiException.badRequest
        AC-->>Client: 400 Invalid email or password
    else credentials valid
        AS->>JS: generateRefreshToken(userId, new jti)
        JS-->>AS: refresh token
        AS->>RT: save(userId, jti)
        AS->>JS: generateAccessToken(userId, role)
        JS-->>AS: access token
        AS-->>AC: AuthSession (UserDto, AuthTokens)
        AC->>CS: authHeaders(tokens)
        CS-->>AC: Set-Cookie headers (access, refresh)
        AC-->>Client: 200 UserDto + auth cookies
    end
```
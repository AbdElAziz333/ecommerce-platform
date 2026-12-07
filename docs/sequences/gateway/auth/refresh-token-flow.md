```mermaid
sequenceDiagram
    autonumber
    actor Client
    participant AC as AuthController
    participant CS as AuthCookieService
    participant AS as AuthService
    participant JS as JwtService
    participant RT as RefreshTokenRepository
    participant UR as UserRepository

    Client->>AC: POST /refresh (refresh cookie)
    AC->>CS: readRefreshToken(request)
    CS-->>AC: token or null
    AC->>AS: refreshToken(token)
    AS->>JS: parseRefreshToken(token)
    JS-->>AS: Claims or empty

    alt token missing, invalid, expired or wrong type
        AS-->>AC: ApiException.unauthorized
        AC-->>Client: 401 Invalid refresh token
    else token valid
        AS->>RT: consume(jti)
        Note over AS,RT: Atomic, so a refresh token can be used<br/>exactly once even with concurrent requests
        RT-->>AS: userId or empty

        alt jti unknown, already used, or userId differs
            AS-->>AC: ApiException.unauthorized
            AC-->>Client: 401 Invalid refresh token
        else jti consumed
            AS->>UR: findById(userId)
            UR-->>AS: User or empty

            alt user deleted
                AS-->>AC: ApiException.unauthorized
                AC-->>Client: 401 User no longer exists
            else user exists
                AS->>JS: generateRefreshToken(userId, new jti)
                AS->>RT: save(userId, new jti)
                AS->>JS: generateAccessToken(userId, role)
                AS-->>AC: AuthTokens
                AC->>CS: signedIn(tokens)
                CS-->>AC: 204 + Set-Cookie (access, refresh)
                AC-->>Client: 204 No Content + rotated cookies
            end
        end
    end
```
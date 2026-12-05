import {createContext, type ReactNode, useCallback, useContext, useEffect, useMemo, useState} from "react";
import {login as loginService, logout as logoutService, signup as signupService} from "../services/authService.ts";
import {getCurrentUser} from "../services/userService.ts";
import {onSessionExpired} from "../services/setupApi.ts";
import type {LoginRequest, SignupRequest} from "../types/authTypes.ts";
import type {User} from "../types/userTypes.ts";
import {mergeGuestCart} from "../services/cartService.ts";

interface AuthContextType {
    user: User | null
    loading: boolean
    isAuthenticated: boolean
    isAdmin: boolean
    login: (credentials: LoginRequest) => Promise<void>
    signup: (request: SignupRequest) => Promise<void>
    logout: () => Promise<void>
    setUser: (user: User | null) => void // e.g. after the profile was edited
}

const AuthContext = createContext<AuthContextType | undefined>(undefined)

export function AuthProvider({children}: { children: ReactNode }) {
    const [user, setUser] = useState<User | null>(null)
    const [loading, setLoading] = useState(true)

    // Restore the session on first load. The cookies are httpOnly, so the only way to know is to ask the backend
    // (a guest simply gets a 401, after the interceptor's refresh attempt fails).
    useEffect(() => {
        let cancelled = false

        getCurrentUser()
            .then((current) => !cancelled && setUser(current))
            .catch(() => !cancelled && setUser(null))
            .finally(() => !cancelled && setLoading(false))

        return () => {
            cancelled = true
        }
    }, [])

    // the refresh failed during a normal session: the user has been signed out
    useEffect(() => onSessionExpired(() => setUser(null)), [])

    const login = useCallback(async (credentials: LoginRequest) => {
        // setUser(await loginService(credentials))
        const current = await loginService(credentials)
        await mergeGuestCart().catch(() => undefined)   // a failed merge must not block login
        setUser(current)
    }, [])

    // signing up also signs in: the backend sets the cookies and returns the user
    const signup = useCallback(async (request: SignupRequest) => {
        // setUser(await signupService(request))
        const current = await signupService(request)
        await mergeGuestCart().catch(() => undefined)
        setUser(current)
    }, [])

    const logout = useCallback(async () => {
        try {
            await logoutService()
        } finally {
            setUser(null)
        }
    }, [])

    const value = useMemo(
        () => ({
            user, loading, isAuthenticated: !!user, isAdmin: user?.role === "ADMIN",
            login, signup, logout, setUser,
        }),
        [user, loading, login, signup, logout],
    )

    return <AuthContext.Provider value={value}>{children}</AuthContext.Provider>
}

export function useAuth() {
    const context = useContext(AuthContext)
    if (!context) throw new Error("useAuth must be used within an AuthProvider")
    return context
}
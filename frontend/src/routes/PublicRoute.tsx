import {Navigate, Outlet, useLocation} from "react-router-dom";
import {useAuth} from "../context/AuthContext.tsx";

// guests only. As soon as login or signup succeeds the user exists, so this sends them on:
// back to the page that asked for a login, or home. The login/signup pages need no navigate() of their own.
export function PublicRoute() {
    const {user, loading} = useAuth()
    const location = useLocation()

    if (loading) return <div className="page"><p className="muted">Loading...</p></div>

    if (user) {
        const from = location.state?.from
        return <Navigate to={from ? from.pathname + (from.search ?? "") : "/home"} replace/>
    }

    return <Outlet/>
}
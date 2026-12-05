import {Navigate, Outlet} from "react-router-dom";
import {useAuth} from "../context/AuthContext.tsx";

// always used inside <ProtectedRoute />, so the session check has finished
// (the old version used a second, separate useAuth hook that started with user = null and kicked admins out)
export function RequireAdmin() {
    const {isAdmin} = useAuth()
    return isAdmin ? <Outlet/> : <Navigate to="/products" replace/>
}
import {Navigate, Outlet, useLocation} from "react-router-dom";
import {useAuth} from "../context/AuthContext.tsx";

export function ProtectedRoute() {
    const {user, loading} = useAuth()
    const location = useLocation()

    if (loading) return <div className="page"><p className="muted">Loading...</p></div>
    if (!user) return <Navigate to="/login" replace state={{from: location}}/> // remembered, so login returns here

    return <Outlet/>
}
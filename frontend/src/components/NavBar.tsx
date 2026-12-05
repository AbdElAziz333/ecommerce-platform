import {Link, NavLink, useNavigate} from "react-router-dom";
import {useAuth} from "../context/AuthContext.tsx";

const linkClass = ({isActive}: { isActive: boolean }) => (isActive ? "active" : "")

export default function NavBar() {
    const {user, isAdmin, logout} = useAuth()
    const navigate = useNavigate()

    async function handleLogout() {
        navigate("/home") // leave first: a protected page would otherwise bounce to /login
        await logout()
    }

    return (
        <nav className="topbar">
            <div className="topbar-inner">
                <Link to="/home" className="brand">Shop</Link>

                <div className="topbar-links">
                    <NavLink to="/products" className={linkClass}>Products</NavLink>
                    <NavLink to="/cart" className={linkClass}>Cart</NavLink>
                    {user && <NavLink to="/orders" className={linkClass}>Orders</NavLink>}
                    {user && <NavLink to="/addresses" className={linkClass}>Addresses</NavLink>}

                    {isAdmin && (
                        <>
                            <span className="divider"/>
                            <NavLink to="/admin/products" className={linkClass}>Manage products</NavLink>
                            <NavLink to="/admin/orders" className={linkClass}>All orders</NavLink>
                        </>
                    )}
                </div>

                <div className="topbar-side">
                    {user ? (
                        <>
                            <NavLink to="/profile" className={linkClass}>{user.firstName}</NavLink>
                            <button onClick={handleLogout}>Log out</button>
                        </>
                    ) : (
                        <>
                            <NavLink to="/login" className={linkClass}>Log in</NavLink>
                            <Link to="/signup" className="btn btn-primary">Sign up</Link>
                        </>
                    )}
                </div>
            </div>
        </nav>
    )
}
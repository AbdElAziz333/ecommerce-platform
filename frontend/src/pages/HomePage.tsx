import {Link} from "react-router-dom";
import {useAuth} from "../context/AuthContext.tsx";

export default function HomePage() {
    const {user, isAdmin} = useAuth()

    return (
        <div className="page">
            <section className="hero">
                <h1>{user ? `Welcome back, ${user.firstName}` : "Welcome to the shop"}</h1>
                <p className="muted">Browse the catalog, add what you like to your cart and check out in a minute.</p>

                <div className="actions">
                    <Link className="btn btn-primary" to="/products">Shop now</Link>
                    {!user && <Link className="btn" to="/signup">Create an account</Link>}
                    {isAdmin && <Link className="btn" to="/admin/products/new">Add a product</Link>}
                </div>
            </section>
        </div>
    )
}
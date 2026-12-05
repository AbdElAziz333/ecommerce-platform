import {useState} from "react";
import {useNavigate} from "react-router-dom";
import {useAuth} from "../../context/AuthContext.tsx";
import {deleteCurrentUser} from "../../services/userService.ts";
import {errorMessage} from "../../utils/errors.ts";
import ProfileForm from "../../components/user/ProfileForm.tsx";
import PasswordForm from "../../components/user/PasswordForm.tsx";

export default function CurrentUserPage() {
    const {user, isAdmin, setUser} = useAuth()
    const navigate = useNavigate()
    const [error, setError] = useState("")

    if (!user) return null // ProtectedRoute guarantees a user; this only satisfies TypeScript

    async function handleDelete() {
        if (!window.confirm("Delete your account? This cannot be undone.")) return

        setError("")
        try {
            await deleteCurrentUser() // the backend clears the cookies
            navigate("/home")
            setUser(null)
        } catch (err) {
            console.error("error deleting account:", err)
            setError(errorMessage(err, "Failed to delete your account"))
        }
    }

    return (
        <div className="page">
            <header>
                <div>
                    <h1>{user.firstName} {user.lastName}</h1>
                    <p className="muted">{user.email}</p>
                </div>
                {isAdmin && <span className="badge status-SHIPPED">Admin</span>}
            </header>

            <ProfileForm/>
            <PasswordForm/>

            {!isAdmin && (
                <section className="card">
                    <h2>Delete account</h2>
                    <p className="muted">Your account and saved addresses will be removed permanently.</p>
                    {error && <p role="alert">{error}</p>}
                    <div className="actions">
                        <button className="btn-danger" onClick={handleDelete}>Delete my account</button>
                    </div>
                </section>
            )}
        </div>
    )
}
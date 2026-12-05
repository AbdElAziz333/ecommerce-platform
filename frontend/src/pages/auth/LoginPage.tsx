import {Link} from "react-router-dom";
import {type SubmitHandler, useForm} from "react-hook-form";
import {useAuth} from "../../context/AuthContext.tsx";
import type {LoginRequest} from "../../types/authTypes.ts";
import {userRules} from "../../utils/userValidation.ts";
import {errorMessage} from "../../utils/errors.ts";

export default function LoginPage() {
    const {login} = useAuth()
    const {
        register,
        handleSubmit,
        setError,
        formState: {errors, isSubmitting},
    } = useForm<LoginRequest>()

    // no navigate() here: once the user is set, PublicRoute sends them to where they were going
    const onSubmit: SubmitHandler<LoginRequest> = async (data) => {
        try {
            await login({email: data.email.trim(), password: data.password})
        } catch (err) {
            console.error("login error:", err)
            setError("root", {message: errorMessage(err, "Could not sign in")})
        }
    }

    return (
        <div className="page">
            <div className="auth-card">
                <h1>Log in</h1>

                <form className="card" onSubmit={handleSubmit(onSubmit)}>
                    {errors.root && <p role="alert">{errors.root.message}</p>}

                    <label>
                        Email
                        <input type="email" autoComplete="email" autoFocus {...register("email", userRules.email)} />
                        {errors.email && <p role="alert">{errors.email.message}</p>}
                    </label>

                    <label>
                        Password
                        <input type="password" autoComplete="current-password"
                               {...register("password", {required: "Password is required"})} />
                        {errors.password && <p role="alert">{errors.password.message}</p>}
                    </label>

                    <button type="submit" disabled={isSubmitting}>
                        {isSubmitting ? "Signing in..." : "Log in"}
                    </button>
                </form>

                <p className="muted">New here? <Link to="/signup">Create an account</Link></p>
            </div>
        </div>
    )
}
import {Link} from "react-router-dom";
import {type SubmitHandler, useForm} from "react-hook-form";
import {useAuth} from "../../context/AuthContext.tsx";
import type {SignupRequest} from "../../types/authTypes.ts";
import {userRules} from "../../utils/userValidation.ts";
import {errorMessage} from "../../utils/errors.ts";

export default function SignupPage() {
    const {signup} = useAuth()
    const {
        register,
        handleSubmit,
        setError,
        formState: {errors, isSubmitting},
    } = useForm<SignupRequest>()

    // signing up signs the user in (the backend sets the cookies), and PublicRoute then moves them on:
    // there is no "now go and log in" step
    const onSubmit: SubmitHandler<SignupRequest> = async (data) => {
        try {
            await signup({
                ...data,
                firstName: data.firstName.trim(),
                lastName: data.lastName.trim(),
                email: data.email.trim(),
            })
        } catch (err) {
            console.error("signup error:", err)
            setError("root", {message: errorMessage(err, "Could not create your account")})
        }
    }

    return (
        <div className="page">
            <div className="auth-card">
                <h1>Create your account</h1>

                <form className="card" onSubmit={handleSubmit(onSubmit)}>
                    {errors.root && <p role="alert">{errors.root.message}</p>}

                    <div className="form-row">
                        <label>
                            First name
                            <input type="text" autoComplete="given-name" {...register("firstName", userRules.firstName)} />
                            {errors.firstName && <p role="alert">{errors.firstName.message}</p>}
                        </label>
                        <label>
                            Last name
                            <input type="text" autoComplete="family-name" {...register("lastName", userRules.lastName)} />
                            {errors.lastName && <p role="alert">{errors.lastName.message}</p>}
                        </label>
                    </div>

                    <label>
                        Email
                        <input type="email" autoComplete="email" {...register("email", userRules.email)} />
                        {errors.email && <p role="alert">{errors.email.message}</p>}
                    </label>

                    <label>
                        Password
                        <input type="password" autoComplete="new-password" {...register("password", userRules.newPassword)} />
                        {errors.password && <p role="alert">{errors.password.message}</p>}
                    </label>

                    <label>
                        Phone number
                        <input type="tel" autoComplete="tel" placeholder="+201001234567" {...register("phoneNumber", userRules.phoneNumber)} />
                        {errors.phoneNumber && <p role="alert">{errors.phoneNumber.message}</p>}
                    </label>

                    <button type="submit" disabled={isSubmitting}>
                        {isSubmitting ? "Creating account..." : "Sign up"}
                    </button>
                </form>

                <p className="muted">Already have an account? <Link to="/login">Log in</Link></p>
            </div>
        </div>
    )
}
import {useState} from "react";
import {type SubmitHandler, useForm} from "react-hook-form";
import {updateCurrentUserPassword} from "../../services/userService.ts";
import {userRules} from "../../utils/userValidation.ts";
import {errorMessage} from "../../utils/errors.ts";

interface Values {
    currentPassword: string
    newPassword: string
    repeatPassword: string
}

export default function PasswordForm() {
    const [changed, setChanged] = useState(false)

    const {
        register,
        handleSubmit,
        getValues,
        reset,
        setError,
        formState: {errors, isSubmitting},
    } = useForm<Values>()

    const onSubmit: SubmitHandler<Values> = async ({currentPassword, newPassword}) => {
        setChanged(false)
        try {
            await updateCurrentUserPassword({currentPassword, newPassword})
            reset()
            setChanged(true) // this device stays signed in; other devices are signed out by the backend
        } catch (err) {
            console.error("error changing password:", err)
            setError("root", {message: errorMessage(err, "Failed to change password")})
        }
    }

    return (
        <form className="card" onSubmit={handleSubmit(onSubmit)}>
            <h2>Change password</h2>

            {errors.root && <p role="alert">{errors.root.message}</p>}
            {changed && <p className="notice">Password changed. Your other devices were signed out.</p>}

            <label>
                Current password
                <input type="password" autoComplete="current-password"
                       {...register("currentPassword", {required: "Enter your current password"})} />
                {errors.currentPassword && <p role="alert">{errors.currentPassword.message}</p>}
            </label>

            <div className="form-row">
                <label>
                    New password
                    <input type="password" autoComplete="new-password" {...register("newPassword", userRules.newPassword)} />
                    {errors.newPassword && <p role="alert">{errors.newPassword.message}</p>}
                </label>
                <label>
                    Repeat new password
                    <input type="password" autoComplete="new-password" {...register("repeatPassword", {
                        validate: (value) => value === getValues("newPassword") || "Passwords do not match",
                    })} />
                    {errors.repeatPassword && <p role="alert">{errors.repeatPassword.message}</p>}
                </label>
            </div>

            <div className="actions">
                <button type="submit" disabled={isSubmitting}>
                    {isSubmitting ? "Changing..." : "Change password"}
                </button>
            </div>
        </form>
    )
}
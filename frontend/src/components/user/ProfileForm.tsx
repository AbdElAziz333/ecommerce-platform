import {useState} from "react";
import {type SubmitHandler, useForm} from "react-hook-form";
import {useAuth} from "../../context/AuthContext.tsx";
import {updateCurrentUser} from "../../services/userService.ts";
import {LANGUAGES, type UpdateUserRequest} from "../../types/userTypes.ts";
import {userRules} from "../../utils/userValidation.ts";
import {formatEnum} from "../../utils/format.ts";
import {errorMessage} from "../../utils/errors.ts";

type Values = Required<UpdateUserRequest>

export default function ProfileForm() {
    const {user, setUser} = useAuth()
    const [saved, setSaved] = useState(false)

    const {
        register,
        handleSubmit,
        setError,
        formState: {errors, isSubmitting, isDirty},
    } = useForm<Values>({
        defaultValues: {
            firstName: user?.firstName,
            lastName: user?.lastName,
            phoneNumber: user?.phoneNumber,
            preferredLanguage: user?.preferredLanguage,
        },
    })

    const onSubmit: SubmitHandler<Values> = async (values) => {
        setSaved(false)
        try {
            setUser(await updateCurrentUser({
                ...values,
                firstName: values.firstName.trim(),
                lastName: values.lastName.trim(),
            }))
            setSaved(true)
        } catch (err) {
            console.error("error updating profile:", err)
            setError("root", {message: errorMessage(err, "Failed to save your details")})
        }
    }

    return (
        <form className="card" onSubmit={handleSubmit(onSubmit)}>
            <h2>Your details</h2>

            {errors.root && <p role="alert">{errors.root.message}</p>}
            {saved && !isDirty && <p className="notice">Saved</p>}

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

            <div className="form-row">
                <label>
                    Phone number
                    <input type="tel" autoComplete="tel" {...register("phoneNumber", userRules.phoneNumber)} />
                    {errors.phoneNumber && <p role="alert">{errors.phoneNumber.message}</p>}
                </label>
                <label>
                    Language
                    <select {...register("preferredLanguage")}>
                        {LANGUAGES.map((l) => <option key={l} value={l}>{formatEnum(l)}</option>)}
                    </select>
                </label>
            </div>

            <div className="actions">
                <button type="submit" disabled={isSubmitting || !isDirty}>
                    {isSubmitting ? "Saving..." : "Save changes"}
                </button>
            </div>
        </form>
    )
}
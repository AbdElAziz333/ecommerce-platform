import {type SubmitHandler, useForm} from "react-hook-form";
import {type AddressDto, type AddressRequest, CITIES} from "../../types/addressTypes.ts";
import {addressRules} from "../../utils/addressValidation.ts";

interface Props {
    address?: AddressDto // present = edit, absent = create
    onSubmit: (values: AddressRequest) => Promise<void>
    onCancel: () => void
}

const EMPTY: AddressRequest = {
    label: "Home",
    streetLine: "",
    city: CITIES[0],
    state: "",
    postalCode: "",
    defaultShipping: false,
}

export default function AddressForm({address, onSubmit, onCancel}: Props) {
    const {
        register,
        handleSubmit,
        setError,
        formState: {errors, isSubmitting},
    } = useForm<AddressRequest>({defaultValues: address ?? EMPTY})

    // The API can only make an address the default, never unset it
    // (to change the default, mark another address instead).
    const alreadyDefault = address?.defaultShipping ?? false

    const submit: SubmitHandler<AddressRequest> = async (values) => {
        try {
            await onSubmit({
                ...values,
                label: values.label.trim(),
                streetLine: values.streetLine.trim(),
                state: values.state.trim(),
                postalCode: values.postalCode.trim(),
                defaultShipping: alreadyDefault || values.defaultShipping,
            })
        } catch (err) {
            console.error("error saving address:", err)
            setError("root", {message: "Failed to save address"})
        }
    }

    return (
        <form className="card" onSubmit={handleSubmit(submit)}>
            <h2>{address ? "Edit address" : "New address"}</h2>

            {errors.root && <p role="alert">{errors.root.message}</p>}

            <div className="form-row">
                <label>
                    Label
                    <input type="text" placeholder="Home, Work..." {...register("label", addressRules.label)} />
                    {errors.label && <p role="alert">{errors.label.message}</p>}
                </label>

                <label>
                    City
                    <select {...register("city", {required: "City is required"})}>
                        {CITIES.map((city) => (
                            <option key={city} value={city}>{city.replace("_", " ")}</option>
                        ))}
                    </select>
                </label>
            </div>

            <label>
                Street line
                <input type="text" placeholder="12 Nile St, Apt 4" {...register("streetLine", addressRules.streetLine)} />
                {errors.streetLine && <p role="alert">{errors.streetLine.message}</p>}
            </label>

            <div className="form-row">
                <label>
                    State
                    <input type="text" {...register("state", addressRules.state)} />
                    {errors.state && <p role="alert">{errors.state.message}</p>}
                </label>

                <label>
                    Postal code
                    <input type="text" {...register("postalCode", addressRules.postalCode)} />
                    {errors.postalCode && <p role="alert">{errors.postalCode.message}</p>}
                </label>
            </div>

            {alreadyDefault ? (
                <span className="badge">Default shipping address</span>
            ) : (
                <label className="checkbox">
                    <input type="checkbox" {...register("defaultShipping")} />
                    Use as default shipping address
                </label>
            )}

            <div className="actions">
                <button type="submit" disabled={isSubmitting}>
                    {isSubmitting ? "Saving..." : "Save address"}
                </button>
                <button type="button" onClick={onCancel} disabled={isSubmitting}>Cancel</button>
            </div>
        </form>
    )
}
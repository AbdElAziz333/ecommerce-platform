import {useEffect, useState} from "react";
import {Link} from "react-router-dom";
import {createAddress, deleteAddress, getAddresses, updateAddress} from "../../services/addressService.ts";
import type {AddressDto, AddressRequest} from "../../types/addressTypes.ts";
import {MAX_ADDRESSES} from "../../utils/addressValidation.ts";
import AddressForm from "../../components/address/AddressForm.tsx";

// null = form closed, "new" = creating, AddressDto = editing that address
type FormState = null | "new" | AddressDto

export default function AddressesPage() {
    const [addresses, setAddresses] = useState<AddressDto[]>([])
    const [formState, setFormState] = useState<FormState>(null)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState("")

    useEffect(() => {
        let cancelled = false // ignore the response if the page unmounts

        async function load() {
            try {
                const data = await getAddresses()
                if (!cancelled) setAddresses(data)
            } catch (err) {
                console.error("error fetching addresses:", err)
                if (!cancelled) setError("Failed to load addresses")
            } finally {
                if (!cancelled) setLoading(false)
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [])

    // Re-fetch after changes: the default address can move and the order depends on it.
    async function handleSave(values: AddressRequest) {
        if (formState === "new") await createAddress(values)
        else if (formState) await updateAddress(formState.id, values)

        setFormState(null)
        setAddresses(await getAddresses())
    }

    async function handleDelete(id: number) {
        if (!window.confirm("Delete this address?")) return

        setError("")
        try {
            await deleteAddress(id)
            if (typeof formState === "object" && formState?.id === id) setFormState(null)
            setAddresses(await getAddresses())
        } catch (err) {
            console.error("error deleting address:", err)
            setError("Failed to delete address")
        }
    }

    const canAdd = !formState && addresses.length < MAX_ADDRESSES

    return (
        <div className="page">
            <header>
                <h1>My addresses</h1>
                {canAdd && (
                    <button className="btn-primary" onClick={() => setFormState("new")}>Add address</button>
                )}
            </header>

            {error && <p role="alert">{error}</p>}

            {formState && (
                <AddressForm
                    key={formState === "new" ? "new" : formState.id}
                    address={formState === "new" ? undefined : formState}
                    onSubmit={handleSave}
                    onCancel={() => setFormState(null)}
                />
            )}

            {loading && <p className="muted">Loading...</p>}
            {!loading && !error && addresses.length === 0 && !formState && (
                <p className="muted">No addresses yet. Add one to use at checkout.</p>
            )}

            <ul>
                {addresses.map((address) => (
                    <li key={address.id}>
                        <div className="card-header">
                            <span className="card-title">
                                {address.label}
                                {address.defaultShipping && <span className="badge">Default</span>}
                            </span>
                            <div className="actions">
                                <button onClick={() => setFormState(address)}>Edit</button>
                                <button className="btn-danger" onClick={() => handleDelete(address.id)}>Delete</button>
                            </div>
                        </div>

                        <p>{address.streetLine}</p>
                        <div className="details">
                            <span>{address.city.replace("_", " ")}</span>
                            <span>{address.state}</span>
                            <span>{address.postalCode}</span>
                        </div>
                    </li>
                ))}
            </ul>

            <nav>
                <Link to="/profile">My Page</Link>
                <Link to="/home">Home</Link>
            </nav>
        </div>
    )
}
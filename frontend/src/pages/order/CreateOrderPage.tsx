import {useEffect, useState} from "react";
import {Link, useNavigate} from "react-router-dom";
import type {CartDto} from "../../types/cartTypes.ts";
import type {AddressDto} from "../../types/addressTypes.ts";
import {PAYMENT_METHODS, type PaymentMethod} from "../../types/orderTypes.ts";
import {getCart} from "../../services/cartService.ts";
import {getAddresses} from "../../services/addressService.ts";
import {createOrder} from "../../services/orderService.ts";
import {formatEnum, formatMoney} from "../../utils/format.ts";

export default function CreateOrderPage() {
    const navigate = useNavigate()
    const [cart, setCart] = useState<CartDto | null>(null)
    const [addresses, setAddresses] = useState<AddressDto[]>([])
    const [addressId, setAddressId] = useState<number | null>(null)
    const [paymentMethod, setPaymentMethod] = useState<PaymentMethod>(PAYMENT_METHODS[0])
    const [notes, setNotes] = useState("")
    const [loading, setLoading] = useState(true)
    const [submitting, setSubmitting] = useState(false)
    const [error, setError] = useState("")

    useEffect(() => {
        let cancelled = false

        async function load() {
            try {
                const [cartData, addressData] = await Promise.all([getCart(), getAddresses()])
                if (cancelled) return
                setCart(cartData)
                setAddresses(addressData)
                setAddressId(addressData[0]?.id ?? null) // the backend lists the default address first
            } catch (err) {
                console.error("error loading checkout:", err)
                if (!cancelled) setError("Failed to load checkout")
            } finally {
                if (!cancelled) setLoading(false)
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [])

    const address = addresses.find((a) => a.id === addressId)
    const cartIsEmpty = !cart || cart.items.length === 0
    const canSubmit = !!address && !cartIsEmpty && !submitting

    async function handleSubmit(e: React.FormEvent) {
        e.preventDefault()
        if (!address) return

        setSubmitting(true)
        setError("")
        try {
            const order = await createOrder({
                shippingAddress: {
                    streetLine: address.streetLine,
                    city: address.city,
                    state: address.state,
                    postalCode: address.postalCode,
                },
                paymentMethod,
                notes: notes.trim() || undefined,
            })
            navigate(`/orders/${order.id}`)
        } catch (err) {
            console.error("error creating order:", err)
            setError("Failed to place order")
            setSubmitting(false)
        }
    }

    if (loading) return <div className="page"><p className="muted">Loading...</p></div>

    return (
        <div className="page">
            <header>
                <h1>Checkout</h1>
            </header>

            {error && <p role="alert">{error}</p>}

            {cartIsEmpty ? (
                <p className="muted">Your cart is empty. <Link to="/products">Browse products</Link></p>
            ) : (
                <p className="muted">
                    {cart.itemCount} items, subtotal {formatMoney(cart.subtotal)} (shipping is added to the order)
                </p>
            )}

            <form onSubmit={handleSubmit}>
                <div className="card">
                    <h2>Shipping address</h2>

                    {addresses.length === 0 ? (
                        <p className="muted">You have no saved addresses. <Link to="/addresses">Add one</Link> to continue.</p>
                    ) : (
                        <div className="options">
                            {addresses.map((a) => (
                                <label key={a.id} className="option">
                                    <input
                                        type="radio"
                                        name="address"
                                        checked={a.id === addressId}
                                        onChange={() => setAddressId(a.id)}
                                    />
                                    <span>
                                        <strong>{a.label}</strong>
                                        {a.defaultShipping && <span className="badge"> Default</span>}
                                        <span className="muted small block">
                                            {a.streetLine}, {formatEnum(a.city)}, {a.state}, {a.postalCode}
                                        </span>
                                    </span>
                                </label>
                            ))}
                            <Link to="/addresses">Manage addresses</Link>
                        </div>
                    )}
                </div>

                <div className="card">
                    <h2>Payment method</h2>
                    <select value={paymentMethod} onChange={(e) => setPaymentMethod(e.target.value as PaymentMethod)}>
                        {PAYMENT_METHODS.map((m) => <option key={m} value={m}>{formatEnum(m)}</option>)}
                    </select>
                </div>

                <div className="card">
                    <h2>Notes <span className="muted small">(optional)</span></h2>
                    <textarea
                        rows={3}
                        maxLength={1000}
                        placeholder="Anything the courier should know?"
                        value={notes}
                        onChange={(e) => setNotes(e.target.value)}
                    />
                </div>

                <button type="submit" disabled={!canSubmit}>
                    {submitting ? "Placing order..." : "Place order"}
                </button>
            </form>

            <nav>
                <Link to="/cart">Back to cart</Link>
            </nav>
        </div>
    )
}
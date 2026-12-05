import {useEffect, useState} from "react";
import {Link} from "react-router-dom";
import type {CartDto} from "../../types/cartTypes.ts";
import {getCart, removeItemFromCart, updateQuantity} from "../../services/cartService.ts";
import {useAuth} from "../../context/AuthContext.tsx";
import {useCartCount} from "../../context/CartContext.tsx";
import {errorMessage} from "../../utils/errors.ts";
import {formatMoney} from "../../utils/format.ts";
import CartItemRow from "../../components/cart/CartItemRow.tsx";

export default function CartPage() {
    const {user} = useAuth()
    const {setItemCount} = useCartCount()
    const [cart, setCart] = useState<CartDto | null>(null)
    const [busyId, setBusyId] = useState<number | null>(null) // the row being changed: its controls are disabled
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState("")

    // every new cart keeps the badge in the top bar in step
    function showCart(next: CartDto) {
        setCart(next)
        setItemCount(next.itemCount)
    }

    useEffect(() => {
        let cancelled = false

        async function load() {
            try {
                const data = await getCart()
                if (cancelled) return
                setCart(data)
                setItemCount(data.itemCount)
            } catch (err) {
                console.error("error fetching cart:", err)
                if (!cancelled) setError("Failed to load your cart")
            } finally {
                if (!cancelled) setLoading(false)
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [setItemCount])

    async function run(variantId: number, action: () => Promise<CartDto>) {
        setBusyId(variantId)
        setError("")
        try {
            showCart(await action())
        } catch (err) {
            console.error("error updating cart:", err)
            setError(errorMessage(err, "Failed to update your cart"))
            // the stock may have changed under us: show what is really in the cart now
            await getCart().then(showCart).catch(() => undefined)
        } finally {
            setBusyId(null)
        }
    }

    if (loading) return <div className="page"><p className="muted">Loading...</p></div>

    if (!cart) {
        return (
            <div className="page">
                <p role="alert">{error || "Failed to load your cart"}</p>
            </div>
        )
    }

    const unavailable = cart.items.filter((i) => !i.inStock).length
    const canCheckout = cart.items.length > 0 && unavailable === 0

    return (
        <div className="page wide">
            <header>
                <h1>Your cart</h1>
            </header>

            {error && <p role="alert">{error}</p>}

            {cart.items.length === 0 ? (
                <div className="card empty">
                    <p className="muted">Your cart is empty.</p>
                    <Link className="btn btn-primary" to="/products">Browse products</Link>
                </div>
            ) : (
                <div className="cart-layout">
                    <ul>
                        {cart.items.map((item) => (
                            <CartItemRow
                                key={item.variantId}
                                item={item}
                                busy={busyId === item.variantId}
                                onQuantityChange={(quantity) => run(item.variantId, () => updateQuantity(item.variantId, quantity))}
                                onRemove={() => run(item.variantId, () => removeItemFromCart(item.variantId))}
                            />
                        ))}
                    </ul>

                    <aside className="card summary">
                        <h2>Order summary</h2>
                        <dl className="summary-lines">
                            <dt>Items</dt>
                            <dd>{cart.itemCount}</dd>
                            <dt>Subtotal</dt>
                            <dd>{formatMoney(cart.subtotal)}</dd>
                        </dl>
                        <p className="muted small">Shipping is added at checkout.</p>

                        {unavailable > 0 && (
                            <p role="alert">
                                {unavailable === 1 ? "One item is" : `${unavailable} items are`} not available in the quantity you chose.
                            </p>
                        )}

                        {canCheckout ? (
                            <Link className="btn btn-primary block-button" to="/checkout">
                                {user ? "Checkout" : "Log in to check out"}
                            </Link>
                        ) : (
                            <button className="block-button" disabled>Checkout</button>
                        )}
                    </aside>
                </div>
            )}

            <nav>
                <Link to="/products">Continue shopping</Link>
                {user && <Link to="/orders">My orders</Link>}
            </nav>
        </div>
    )
}
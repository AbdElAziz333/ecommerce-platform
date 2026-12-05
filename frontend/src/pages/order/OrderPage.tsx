import {useEffect, useState} from "react";
import {Link, useParams} from "react-router-dom";
import {ORDER_TRANSITIONS, type OrderDto, type OrderStatus} from "../../types/orderTypes.ts";
import {cancelOrder, getAdminOrder, getOrder, updateOrderStatus} from "../../services/orderService.ts";
import {formatEnum} from "../../utils/format.ts";
import OrderDetails from "../../components/order/OrderDetails.tsx";

// Customers can cancel their own order while it is cancellable.
// Admins (admin = true) get a button for every valid next status.
export default function OrderPage({admin = false}: { admin?: boolean }) {
    const {id} = useParams<{ id: string }>()
    const [order, setOrder] = useState<OrderDto | null>(null)
    const [error, setError] = useState("")

    const listPath = admin ? "/admin/orders" : "/orders"

    useEffect(() => {
        if (!id) return
        let cancelled = false

        async function load(id: string) {
            try {
                const data = admin ? await getAdminOrder(id) : await getOrder(id)
                if (!cancelled) setOrder(data)
            } catch (err) {
                console.error("error fetching order:", err)
                if (!cancelled) setError("Order not found")
            }
        }

        load(id)
        return () => {
            cancelled = true
        }
    }, [id, admin])

    async function handleAction(order: OrderDto, status: OrderStatus) {
        if (status === "CANCELLED" && !window.confirm("Cancel this order?")) return

        setError("")
        try {
            setOrder(admin ? await updateOrderStatus(order.id, status) : await cancelOrder(order.id))
        } catch (err) {
            console.error("error updating order:", err)
            setError("Failed to update order")
        }
    }

    if (!order) {
        return (
            <div className="page">
                {error ? <p role="alert">{error}</p> : <p className="muted">Loading...</p>}
                <nav><Link to={listPath}>All orders</Link></nav>
            </div>
        )
    }

    const next = ORDER_TRANSITIONS[order.status]
    const actions = admin ? next : next.filter((s) => s === "CANCELLED")

    return (
        <div className="page">
            {error && <p role="alert">{error}</p>}

            <OrderDetails order={order}>
                {actions.map((status) => (
                    <button
                        key={status}
                        className={status === "CANCELLED" ? "btn-danger" : "btn-primary"}
                        onClick={() => handleAction(order, status)}
                    >
                        {status === "CANCELLED" ? "Cancel order" : `Mark as ${formatEnum(status).toLowerCase()}`}
                    </button>
                ))}
            </OrderDetails>

            <nav>
                <Link to={listPath}>All orders</Link>
                <Link to="/home">Home</Link>
            </nav>
        </div>
    )
}
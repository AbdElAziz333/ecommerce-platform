import {useEffect, useState} from "react";
import {Link} from "react-router-dom";
import {ORDER_STATUSES, type OrderStatus, type OrderSummaryDto} from "../../types/orderTypes.ts";
import {getAdminOrders, getOrders} from "../../services/orderService.ts";
import {formatEnum} from "../../utils/format.ts";
import OrderList from "../../components/order/OrderList.tsx";
import Pager from "../../components/Pager.tsx";

const PAGE_SIZE = 10 // keep in sync with the backend's page size

// One page for both audiences: customers see their own orders,
// admins (admin = true) see everyone's and can filter by status.
export default function OrdersPage({admin = false}: { admin?: boolean }) {
    const [orders, setOrders] = useState<OrderSummaryDto[]>([])
    const [page, setPage] = useState(0)
    const [status, setStatus] = useState<OrderStatus | "">("")
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState("")

    useEffect(() => {
        let cancelled = false // ignore stale responses when page/filter changes

        async function load() {
            setLoading(true)
            setError("")

            try {
                const data = admin ? await getAdminOrders(page, status || undefined) : await getOrders(page)
                if (!cancelled) setOrders(data)
            } catch (err) {
                console.error("error fetching orders:", err)
                if (!cancelled) setError("Failed to load orders")
            } finally {
                if (!cancelled) setLoading(false)
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [admin, page, status])

    function handleFilter(next: OrderStatus | "") {
        setStatus(next)
        setPage(0)
    }

    return (
        <div className="page">
            <header>
                <h1>{admin ? "All orders" : "My orders"}</h1>
                {admin && (
                    <select value={status} onChange={(e) => handleFilter(e.target.value as OrderStatus | "")}>
                        <option value="">All statuses</option>
                        {ORDER_STATUSES.map((s) => <option key={s} value={s}>{formatEnum(s)}</option>)}
                    </select>
                )}
            </header>

            {error && <p role="alert">{error}</p>}
            {loading && <p className="muted">Loading...</p>}
            {!loading && !error && orders.length === 0 && (
                <p className="muted">{admin ? "No orders match this filter." : "No orders yet. Your purchases will show up here."}</p>
            )}

            <OrderList orders={orders} basePath={admin ? "/admin/orders" : "/orders"}/>

            {(page > 0 || orders.length > 0) && (
                <Pager page={page} loading={loading} hasNext={orders.length >= PAGE_SIZE} onChange={setPage}/>
            )}

            <nav>
                {!admin && <Link to="/profile">My Page</Link>}
                <Link to="/home">Home</Link>
            </nav>
        </div>
    )
}
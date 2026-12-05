import {Link} from "react-router-dom";
import type {OrderSummaryDto} from "../../types/orderTypes.ts";
import {formatDate, formatEnum, formatMoney} from "../../utils/format.ts";
import StatusBadge from "./StatusBadge.tsx";

interface Props {
    orders: OrderSummaryDto[]
    basePath: string // "/orders" or "/admin/orders"
}

export default function OrderList({orders, basePath}: Props) {
    return (
        <ul>
            {orders.map((order) => (
                <li key={order.id} className="order-row">
                    <div>
                        <div className="card-title">
                            <Link to={`${basePath}/${order.id}`}>Order #{order.orderNumber}</Link>
                            <StatusBadge status={order.status}/>
                        </div>
                        <div className="details">
                            <span>{formatDate(order.createdAt)}</span>
                            <span>Payment: {formatEnum(order.paymentStatus)}</span>
                        </div>
                    </div>
                    <strong>{formatMoney(order.totalAmount)}</strong>
                </li>
            ))}
        </ul>
    )
}
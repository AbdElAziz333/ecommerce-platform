import type {ReactNode} from "react";
import type {OrderDto} from "../../types/orderTypes.ts";
import {formatDate, formatEnum, formatMoney} from "../../utils/format.ts";
import StatusBadge from "./StatusBadge.tsx";

interface Props {
    order: OrderDto
    children?: ReactNode // action buttons
}

export default function OrderDetails({order, children}: Props) {
    const a = order.shippingAddress

    return (
        <>
            <header>
                <h1>Order #{order.orderNumber}</h1>
                <StatusBadge status={order.status}/>
            </header>

            <div className="card">
                <dl className="info">
                    <dt>Placed</dt>
                    <dd>{formatDate(order.createdAt)}</dd>

                    <dt>Payment</dt>
                    <dd>{formatEnum(order.paymentMethod)} <StatusBadge status={order.paymentStatus}/></dd>

                    <dt>Ship to</dt>
                    <dd>{a.streetLine}, {formatEnum(a.city)}, {a.state}, {a.postalCode}</dd>

                    {order.notes && (<><dt>Notes</dt><dd>{order.notes}</dd></>)}

                    <dt>Order id</dt>
                    <dd className="muted">{order.id}</dd>
                </dl>
            </div>

            <div className="card">
                <h2>Items</h2>
                <div className="table-wrap">
                    <table>
                        <thead>
                        <tr>
                            <th>Product</th>
                            <th className="num">Qty</th>
                            <th className="num">Price</th>
                            <th className="num">Total</th>
                        </tr>
                        </thead>
                        <tbody>
                        {order.items.map((item) => (
                            <tr key={item.variantId}>
                                <td>
                                    {item.productName}
                                    <div className="muted small">
                                        {item.sku}
                                        {Object.entries(item.options).map(([k, v]) => ` · ${k}: ${v}`)}
                                    </div>
                                </td>
                                <td className="num">{item.quantity}</td>
                                <td className="num">{formatMoney(item.unitPrice)}</td>
                                <td className="num">{formatMoney(item.lineTotal)}</td>
                            </tr>
                        ))}
                        </tbody>
                    </table>
                </div>

                <dl className="totals">
                    <dt>Subtotal</dt>
                    <dd>{formatMoney(order.subtotal)}</dd>
                    <dt>Shipping</dt>
                    <dd>{formatMoney(order.shippingAmount)}</dd>
                    <dt className="grand">Total</dt>
                    <dd className="grand">{formatMoney(order.totalAmount)}</dd>
                </dl>
            </div>

            {children && <div className="actions">{children}</div>}
        </>
    )
}
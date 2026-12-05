import {Link} from "react-router-dom";
import type {CartItemDto} from "../../types/cartTypes.ts";
import {formatMoney} from "../../utils/format.ts";
import {optionsLabel} from "../../utils/product.ts";
import {maxQuantityFor} from "../../utils/cart.ts";
import QuantityStepper from "./QuantityStepper.tsx";

interface Props {
    item: CartItemDto
    busy: boolean
    onQuantityChange: (quantity: number) => void
    onRemove: () => void
}

export default function CartItemRow({item, busy, onQuantityChange, onRemove}: Props) {
    const outOfStock = item.availableStock === 0

    return (
        <li className={`cart-row${item.inStock ? "" : " unavailable"}`}>
            <Link to={`/products/${item.slug}`}>
                {item.imageUrl
                    ? <img className="cart-thumb" src={item.imageUrl} alt={item.name} loading="lazy"/>
                    : <div className="cart-thumb placeholder">No image</div>}
            </Link>

            <div className="cart-info">
                <h3><Link to={`/products/${item.slug}`}>{item.name}</Link></h3>
                <p className="muted small">{optionsLabel(item.options) || item.sku}</p>
                <p className="muted small">{formatMoney(item.unitPrice)} each</p>

                {outOfStock && <p role="alert">Out of stock. Remove it to continue.</p>}
                {!outOfStock && !item.inStock && (
                    <p role="alert">
                        Only {item.availableStock} left.{" "}
                        <button type="button" disabled={busy} onClick={() => onQuantityChange(item.availableStock)}>
                            Set to {item.availableStock}
                        </button>
                    </p>
                )}
            </div>

            <div className="cart-side">
                <strong>{formatMoney(item.lineTotal)}</strong>
                {!outOfStock && (
                    <QuantityStepper value={item.quantity} max={maxQuantityFor(item)} disabled={busy}
                                     onChange={onQuantityChange}/>
                )}
                <button type="button" className="btn-danger" disabled={busy} onClick={onRemove}>Remove</button>
            </div>
        </li>
    )
}
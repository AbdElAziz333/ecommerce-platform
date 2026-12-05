import type {ReactNode} from "react";
import {Link} from "react-router-dom";
import type {ProductDto} from "../../types/productTypes.ts";
import {formatMoney} from "../../utils/format.ts";
import {primaryImage} from "../../utils/product.ts";
import ProductImage from "./ProductImage.tsx";

interface Props {
    product: ProductDto
    to: string
    children?: ReactNode // extra actions (admin buttons)
}

export default function ProductCard({product, to, children}: Props) {
    return (
        <article className="card product-card">
            <Link to={to}>
                <ProductImage image={primaryImage(product.images)} alt={product.name}/>
            </Link>

            <div className="product-body">
                <h3><Link to={to}>{product.name}</Link></h3>
                <p className="muted small">{product.shortDescription}</p>

                <div className="product-footer">
                    <strong>From {formatMoney(product.priceFrom)}</strong>
                    {children}
                </div>
            </div>
        </article>
    )
}
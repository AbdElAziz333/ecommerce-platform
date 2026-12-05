import {useEffect, useState} from "react";
import {Link, useNavigate, useParams} from "react-router-dom";
import type {ProductDto} from "../../types/productTypes.ts";
import {getProductBySlug} from "../../services/productService.ts";
import {addItemToCart} from "../../services/cartService.ts";
import {formatMoney} from "../../utils/format.ts";
import {imagesForVariant, optionsLabel} from "../../utils/product.ts";
import ImageGallery from "../../components/product/ImageGallery.tsx";

const MAX_QUANTITY = 99

export default function ProductPage() {
    const {slug} = useParams<{ slug: string }>()
    const navigate = useNavigate()

    const [product, setProduct] = useState<ProductDto | null>(null)
    const [variantId, setVariantId] = useState<number | null>(null)
    const [quantity, setQuantity] = useState(1)
    const [adding, setAdding] = useState(false)
    const [error, setError] = useState("")

    useEffect(() => {
        if (!slug) return
        let cancelled = false

        async function load(slug: string) {
            try {
                const data = await getProductBySlug(slug)
                if (cancelled) return
                setProduct(data)
                setVariantId(data.variants.find((v) => v.stockQuantity > 0)?.id ?? data.variants[0]?.id ?? null)
            } catch (err) {
                console.error("error fetching product:", err)
                if (!cancelled) setError("Product not found")
            }
        }

        load(slug)
        return () => {
            cancelled = true
        }
    }, [slug])

    function selectVariant(id: number) {
        setVariantId(id)
        setQuantity(1)
    }

    async function handleAddToCart(e: React.FormEvent) {
        e.preventDefault()
        if (!variant) return

        setAdding(true)
        setError("")
        try {
            await addItemToCart({variantId: variant.id, quantity})
            navigate("/cart")
        } catch (err) {
            console.error("error adding item to cart:", err)
            setError("Failed to add item to cart")
            setAdding(false)
        }
    }

    if (!product) {
        return (
            <div className="page">
                {error ? <p role="alert">{error}</p> : <p className="muted">Loading...</p>}
                <nav><Link to="/products">All products</Link></nav>
            </div>
        )
    }

    const variant = product.variants.find((v) => v.id === variantId)
    const inStock = !!variant && variant.stockQuantity > 0
    const maxQuantity = Math.min(MAX_QUANTITY, variant?.stockQuantity ?? 1)

    return (
        <div className="page wide">
            <div className="product-layout">
                <ImageGallery images={imagesForVariant(product.images, variantId)} alt={product.name}/>

                <div>
                    <h1>{product.name}</h1>
                    <p className="muted">{product.shortDescription}</p>
                    <p className="price">
                        {variant ? formatMoney(variant.price) : `From ${formatMoney(product.priceFrom)}`}
                    </p>

                    {product.variants.length === 0 ? (
                        <p className="muted">No variants available.</p>
                    ) : (
                        <form onSubmit={handleAddToCart}>
                            <div className="options">
                                {product.variants.map((v) => (
                                    <label key={v.id} className={`option${v.stockQuantity === 0 ? " sold-out" : ""}`}>
                                        <input
                                            type="radio"
                                            name="variant"
                                            checked={v.id === variantId}
                                            onChange={() => selectVariant(v.id)}
                                        />
                                        <span>
                                            <strong>{optionsLabel(v.optionValues) || v.sku}</strong>
                                            <span className="muted small block">
                                                {v.sku} · {formatMoney(v.price)} ·{" "}
                                                {v.stockQuantity > 0 ? `${v.stockQuantity} in stock` : "out of stock"}
                                            </span>
                                        </span>
                                    </label>
                                ))}
                            </div>

                            <label>
                                Quantity
                                <input
                                    type="number"
                                    min={1}
                                    max={maxQuantity}
                                    value={quantity}
                                    disabled={!inStock}
                                    onChange={(e) => setQuantity(Math.max(1, Number(e.target.value) || 1))}
                                />
                            </label>

                            {error && <p role="alert">{error}</p>}

                            <button type="submit" disabled={!inStock || quantity > maxQuantity || adding}>
                                {adding ? "Adding..." : inStock ? "Add to cart" : "Out of stock"}
                            </button>
                        </form>
                    )}

                    <h2 className="section-title">About this product</h2>
                    <p className="description">{product.description}</p>
                </div>
            </div>

            <nav>
                <Link to="/products">All products</Link>
                <Link to="/cart">Cart</Link>
            </nav>
        </div>
    )
}
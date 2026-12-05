import {useEffect, useState} from "react";
import {Link, useNavigate, useParams} from "react-router-dom";
import type {ProductDetails, ProductDto} from "../../types/productTypes.ts";
import {
    addVariant,
    deleteProduct,
    deleteVariant,
    getAdminProduct,
    updateProduct,
    updateVariant
} from "../../services/productService.ts";
import {formatMoney} from "../../utils/format.ts";
import ProductForm from "../../components/product/ProductForm.tsx";
import ImageManager from "../../components/product/ImageManager.tsx";
import VariantForm, {optionsToText} from "../../components/product/VariantForm.tsx";

export default function EditProductPage() {
    const {id} = useParams<{ id: string }>()
    const productId = Number(id)
    const navigate = useNavigate()

    const [product, setProduct] = useState<ProductDto | null>(null)
    const [editingVariantId, setEditingVariantId] = useState<number | null>(null)
    const [message, setMessage] = useState("")
    const [error, setError] = useState("")

    useEffect(() => {
        let cancelled = false

        async function load() {
            try {
                const data = await getAdminProduct(productId)
                if (!cancelled) setProduct(data)
            } catch (err) {
                console.error("error fetching product:", err)
                if (!cancelled) setError("Product not found")
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [productId])

    async function handleSave(details: ProductDetails) {
        setProduct(await updateProduct(productId, details))
        setMessage("Product saved")
    }

    async function handleDeleteVariant(variantId: number) {
        if (!window.confirm("Delete this variant? Its images stay on the product.")) return

        setError("")
        try {
            await deleteVariant(productId, variantId)
            setProduct(await getAdminProduct(productId)) // the variant's images become product-level, so reload
        } catch (err) {
            console.error("error deleting variant:", err)
            setError("Failed to delete variant")
        }
    }

    async function handleDeleteProduct() {
        if (!window.confirm("Delete this product and all of its images?")) return

        setError("")
        try {
            await deleteProduct(productId)
            navigate("/admin/products")
        } catch (err) {
            console.error("error deleting product:", err)
            setError("Failed to delete product")
        }
    }

    if (!product) {
        return (
            <div className="page">
                {error ? <p role="alert">{error}</p> : <p className="muted">Loading...</p>}
                <nav><Link to="/admin/products">Manage products</Link></nav>
            </div>
        )
    }

    return (
        <div className="page">
            <header>
                <h1>Edit product</h1>
                <Link to={`/products/${product.slug}`}>View in shop</Link>
            </header>

            {error && <p role="alert">{error}</p>}
            {message && <p className="notice">{message}</p>}

            <ProductForm initial={product} submitLabel="Save product" onSubmit={handleSave}/>

            <ImageManager product={product} onChange={setProduct}/>

            <section className="card">
                <h2>Variants</h2>
                <ul>
                    {product.variants.map((v) => (
                        <li key={v.id}>
                            {editingVariantId === v.id ? (
                                <VariantForm
                                    initial={v}
                                    submitLabel="Save variant"
                                    onCancel={() => setEditingVariantId(null)}
                                    onSubmit={async (data) => {
                                        setProduct(await updateVariant(productId, v.id, data))
                                        setEditingVariantId(null)
                                    }}
                                />
                            ) : (
                                <div className="row">
                                    <span>
                                        {v.sku} · {formatMoney(v.price)} · stock {v.stockQuantity}
                                        <span className="muted small block">{optionsToText(v.optionValues)}</span>
                                    </span>
                                    <div className="actions">
                                        <button onClick={() => setEditingVariantId(v.id)}>Edit</button>
                                        <button className="btn-danger" onClick={() => handleDeleteVariant(v.id)}>Delete</button>
                                    </div>
                                </div>
                            )}
                        </li>
                    ))}
                </ul>

                <h2 className="section-title">Add variant</h2>
                <VariantForm
                    submitLabel="Add variant"
                    onSubmit={async (data) => setProduct(await addVariant(productId, data))}
                />
            </section>

            <div className="actions">
                <button className="btn-danger" onClick={handleDeleteProduct}>Delete product</button>
            </div>

            <nav>
                <Link to="/admin/products">Manage products</Link>
            </nav>
        </div>
    )
}
import {useEffect, useState} from "react";
import {Link} from "react-router-dom";
import type {ProductDto} from "../../types/productTypes.ts";
import {deleteProduct, getProducts} from "../../services/productService.ts";
import ProductCard from "../../components/product/ProductCard.tsx";
import Pager from "../../components/Pager.tsx";

const PAGE_SIZE = 100 // ProductService.PAGE_SIZE on the backend

// One page for both audiences: shoppers browse (cards open the product),
// admins (admin = true) manage the catalog (cards open the editor, with a delete button).
export default function ProductsPage({admin = false}: { admin?: boolean }) {
    const [products, setProducts] = useState<ProductDto[]>([])
    const [page, setPage] = useState(0)
    const [loading, setLoading] = useState(true)
    const [error, setError] = useState("")

    useEffect(() => {
        let cancelled = false // ignore stale responses when the page changes

        async function load() {
            setLoading(true)
            setError("")

            try {
                const data = await getProducts(page)
                if (!cancelled) setProducts(data)
            } catch (err) {
                console.error("error fetching products:", err)
                if (!cancelled) setError("Failed to load products")
            } finally {
                if (!cancelled) setLoading(false)
            }
        }

        load()
        return () => {
            cancelled = true
        }
    }, [page])

    async function handleDelete(product: ProductDto) {
        if (!window.confirm(`Delete "${product.name}"?`)) return

        setError("")
        try {
            await deleteProduct(product.id)
            setProducts((prev) => prev.filter((p) => p.id !== product.id))
        } catch (err) {
            console.error("error deleting product:", err)
            setError("Failed to delete product")
        }
    }

    return (
        <div className="page wide">
            <header>
                <h1>{admin ? "Manage products" : "Products"}</h1>
                {admin && <Link className="btn btn-primary" to="/admin/products/new">New product</Link>}
            </header>

            {error && <p role="alert">{error}</p>}
            {loading && <p className="muted">Loading...</p>}
            {!loading && !error && products.length === 0 && <p className="muted">No products found.</p>}

            <div className="product-grid">
                {products.map((product) => (
                    <ProductCard
                        key={product.id}
                        product={product}
                        to={admin ? `/admin/products/${product.id}/edit` : `/products/${product.slug}`}
                    >
                        {admin && (
                            <button className="btn-danger" onClick={() => handleDelete(product)}>Delete</button>
                        )}
                    </ProductCard>
                ))}
            </div>

            {(page > 0 || products.length > 0) && (
                <Pager page={page} loading={loading} hasNext={products.length >= PAGE_SIZE} onChange={setPage}/>
            )}

            <nav>
                <Link to="/home">Home</Link>
                {!admin && <Link to="/cart">Cart</Link>}
            </nav>
        </div>
    )
}
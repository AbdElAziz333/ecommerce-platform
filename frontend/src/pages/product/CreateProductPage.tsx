import {useState} from "react";
import {Link, useNavigate} from "react-router-dom";
import type {ProductDetails, VariantRequest} from "../../types/productTypes.ts";
import {createProduct} from "../../services/productService.ts";
import {formatMoney} from "../../utils/format.ts";
import {MAX_VARIANTS} from "../../utils/product.ts";
import ProductForm from "../../components/product/ProductForm.tsx";
import VariantForm, {optionsToText} from "../../components/product/VariantForm.tsx";

export default function CreateProductPage() {
    const navigate = useNavigate()
    const [variants, setVariants] = useState<VariantRequest[]>([])
    const [variantsError, setVariantsError] = useState("")

    async function handleCreate(details: ProductDetails) {
        if (variants.length === 0) {
            setVariantsError("Add at least one variant")
            return
        }

        const created = await createProduct({...details, variants})
        navigate(`/admin/products/${created.id}/edit`) // images are added there, once the product exists
    }

    function handleAddVariant(variant: VariantRequest) {
        if (variants.length >= MAX_VARIANTS) throw new Error(`Max ${MAX_VARIANTS} variants`)
        setVariants([...variants, variant])
        setVariantsError("")
    }

    return (
        <div className="page">
            <header>
                <h1>New product</h1>
            </header>

            <ProductForm submitLabel="Create product" onSubmit={handleCreate}>
                <section>
                    <h2>Variants ({variants.length}/{MAX_VARIANTS})</h2>
                    {variantsError && <p role="alert">{variantsError}</p>}

                    <ul>
                        {variants.map((v, i) => (
                            <li key={i} className="row">
                                <span>
                                    {v.sku} · {formatMoney(v.price)} · stock {v.stockQuantity}
                                    <span className="muted small block">{optionsToText(v.optionValues)}</span>
                                </span>
                                <button
                                    type="button"
                                    className="btn-danger"
                                    onClick={() => setVariants(variants.filter((_, idx) => idx !== i))}
                                >
                                    Remove
                                </button>
                            </li>
                        ))}
                    </ul>

                    <VariantForm submitLabel="Add variant" onSubmit={handleAddVariant}/>
                </section>

                <p className="muted small">You can add images right after the product is created.</p>
            </ProductForm>

            <nav>
                <Link to="/admin/products">Manage products</Link>
            </nav>
        </div>
    )
}
import {useState} from "react";
import type {ProductDto} from "../../types/productTypes.ts";
import {deleteImage, getAdminProduct, setPrimaryImage, uploadImage} from "../../services/productService.ts";
import {IMAGE_TYPES, MAX_IMAGES, validateImageFile} from "../../utils/product.ts";

interface Props {
    product: ProductDto
    onChange: (product: ProductDto) => void
}

// admin: upload, delete and pick the primary image of a product
export default function ImageManager({product, onChange}: Props) {
    const [variantId, setVariantId] = useState("") // "" = the whole product
    const [busy, setBusy] = useState(false)
    const [error, setError] = useState("")

    const skuById = new Map(product.variants.map((v) => [v.id, v.sku]))

    async function run(action: () => Promise<unknown>, failMessage: string) {
        setBusy(true)
        setError("")
        try {
            await action()
        } catch (err) {
            console.error(failMessage, err)
            setError(failMessage)
        }
        try {
            onChange(await getAdminProduct(product.id)) // always resync, even after a partial failure
        } catch (err) {
            console.error("error reloading product:", err)
        } finally {
            setBusy(false)
        }
    }

    async function handleFiles(e: React.ChangeEvent<HTMLInputElement>) {
        const files = Array.from(e.target.files ?? [])
        e.target.value = "" // lets the admin pick the same file again
        if (files.length === 0) return

        if (product.images.length + files.length > MAX_IMAGES) {
            setError(`A product can have at most ${MAX_IMAGES} images`)
            return
        }
        const invalid = files.map(validateImageFile).find(Boolean)
        if (invalid) {
            setError(invalid)
            return
        }

        await run(async () => {
            for (const file of files) {
                await uploadImage(product.id, file, variantId ? Number(variantId) : undefined)
            }
        }, "Failed to upload images")
    }

    function handleDelete(imageId: number) {
        if (!window.confirm("Delete this image?")) return
        return run(() => deleteImage(product.id, imageId), "Failed to delete image")
    }

    return (
        <section className="card">
            <h2>Images ({product.images.length}/{MAX_IMAGES})</h2>

            {error && <p role="alert">{error}</p>}
            {product.images.length === 0 && <p className="muted">No images yet. The first one you upload becomes the primary image.</p>}

            <ul className="image-grid">
                {product.images.map((image) => (
                    <li key={image.id}>
                        <img src={image.url} alt=""/>
                        <div className="image-meta">
                            {image.primary && <span className="badge">Primary</span>}
                            <span className="muted small">
                                {image.variantId ? skuById.get(image.variantId) ?? "Variant" : "Whole product"}
                            </span>
                        </div>
                        <div className="actions">
                            {!image.primary && (
                                <button
                                    type="button"
                                    disabled={busy}
                                    onClick={() => run(() => setPrimaryImage(product.id, image.id), "Failed to set primary image")}
                                >
                                    Make primary
                                </button>
                            )}
                            <button type="button" className="btn-danger" disabled={busy} onClick={() => handleDelete(image.id)}>
                                Delete
                            </button>
                        </div>
                    </li>
                ))}
            </ul>

            <div className="upload">
                <label>
                    Show for
                    <select value={variantId} onChange={(e) => setVariantId(e.target.value)}>
                        <option value="">Whole product</option>
                        {product.variants.map((v) => <option key={v.id} value={v.id}>{v.sku}</option>)}
                    </select>
                </label>

                <label className="file-button">
                    <input type="file" hidden multiple accept={IMAGE_TYPES.join(",")} disabled={busy} onChange={handleFiles}/>
                    {busy ? "Working..." : "Upload images"}
                </label>
            </div>
            <p className="muted small">JPEG, PNG or WebP, up to 5 MB each.</p>
        </section>
    )
}
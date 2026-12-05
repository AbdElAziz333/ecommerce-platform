import {useState} from "react";
import type {OptionValues, VariantRequest} from "../../types/productTypes.ts";

export function optionsToText(options: OptionValues): string {
    return Object.entries(options).map(([k, v]) => `${k}=${v}`).join(", ")
}

// "Color=Red, Size=M" -> {Color: "Red", Size: "M"}
function parseOptions(text: string): OptionValues {
    const result: OptionValues = {}

    for (const part of text.split(",").map((p) => p.trim()).filter(Boolean)) {
        const [key, ...rest] = part.split("=")
        const k = key.trim()
        const v = rest.join("=").trim()

        if (!k || !v) throw new Error(`Invalid option "${part}", use key=value`)
        if (k.length > 50 || v.length > 100) throw new Error(`Option "${part}" is too long`)
        result[k] = v
    }

    if (Object.keys(result).length > 10) throw new Error("Max 10 options")
    return result
}

interface Props {
    initial?: VariantRequest
    submitLabel: string
    onSubmit: (variant: VariantRequest) => void | Promise<void>
    onCancel?: () => void
}

// not a <form>: it is rendered inside the product form, and nested forms are invalid HTML
export default function VariantForm({initial, submitLabel, onSubmit, onCancel}: Props) {
    const [sku, setSku] = useState(initial?.sku ?? "")
    const [price, setPrice] = useState(initial ? String(initial.price) : "")
    const [stock, setStock] = useState(initial ? String(initial.stockQuantity) : "0")
    const [options, setOptions] = useState(initial ? optionsToText(initial.optionValues) : "")
    const [error, setError] = useState("")

    async function handleSubmit() {
        try {
            const trimmedSku = sku.trim()
            const priceNum = Number(price)
            const stockNum = Number(stock)

            if (!trimmedSku || trimmedSku.length > 255) throw new Error("SKU is required (max 255 characters)")
            if (!(priceNum > 0)) throw new Error("Price must be positive")
            if (!Number.isInteger(stockNum) || stockNum < 0) throw new Error("Stock must be 0 or more")

            await onSubmit({
                sku: trimmedSku,
                price: priceNum,
                stockQuantity: stockNum,
                optionValues: parseOptions(options),
            })

            if (!initial) {
                setSku("")
                setPrice("")
                setStock("0")
                setOptions("")
            }
            setError("")
        } catch (err) {
            setError(err instanceof Error ? err.message : "Failed to save variant")
        }
    }

    return (
        <div className="variant-form">
            <label>
                SKU
                <input type="text" value={sku} onChange={(e) => setSku(e.target.value)}/>
            </label>
            <label>
                Price
                <input type="number" step="0.01" min="0" value={price} onChange={(e) => setPrice(e.target.value)}/>
            </label>
            <label>
                Stock
                <input type="number" min="0" value={stock} onChange={(e) => setStock(e.target.value)}/>
            </label>
            <label>
                Options
                <input type="text" placeholder="Color=Red, Size=M" value={options} onChange={(e) => setOptions(e.target.value)}/>
            </label>

            {error && <p role="alert" className="full">{error}</p>}

            <div className="actions full">
                <button type="button" onClick={handleSubmit}>{submitLabel}</button>
                {onCancel && <button type="button" onClick={onCancel}>Cancel</button>}
            </div>
        </div>
    )
}
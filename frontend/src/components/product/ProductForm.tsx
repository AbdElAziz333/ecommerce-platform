import type {ReactNode} from "react";
import {type SubmitHandler, useForm} from "react-hook-form";
import type {ProductDetails} from "../../types/productTypes.ts";
import {productRules} from "../../utils/product.ts";

interface Props {
    initial?: ProductDetails // present = edit, absent = create
    submitLabel: string
    onSubmit: (details: ProductDetails) => Promise<void>
    children?: ReactNode // extra sections rendered above the submit button (variants on the create page)
}

const EMPTY: ProductDetails = {name: "", description: "", shortDescription: ""}

export default function ProductForm({initial, submitLabel, onSubmit, children}: Props) {
    const {
        register,
        handleSubmit,
        setError,
        formState: {errors, isSubmitting},
    } = useForm<ProductDetails>({defaultValues: initial ?? EMPTY})

    const submit: SubmitHandler<ProductDetails> = async (values) => {
        try {
            await onSubmit({
                name: values.name.trim(),
                description: values.description.trim(),
                shortDescription: values.shortDescription.trim(),
            })
        } catch (err) {
            console.error("error saving product:", err)
            setError("root", {message: "Failed to save product"})
        }
    }

    return (
        <form className="card" onSubmit={handleSubmit(submit)}>
            {errors.root && <p role="alert">{errors.root.message}</p>}

            <label>
                Name
                <input type="text" {...register("name", productRules.name)} />
                {errors.name && <p role="alert">{errors.name.message}</p>}
            </label>

            <label>
                Short description
                <textarea rows={2} {...register("shortDescription", productRules.shortDescription)} />
                {errors.shortDescription && <p role="alert">{errors.shortDescription.message}</p>}
            </label>

            <label>
                Description
                <textarea rows={6} {...register("description", productRules.description)} />
                {errors.description && <p role="alert">{errors.description.message}</p>}
            </label>

            {children}

            <div className="actions">
                <button type="submit" disabled={isSubmitting}>
                    {isSubmitting ? "Saving..." : submitLabel}
                </button>
            </div>
        </form>
    )
}
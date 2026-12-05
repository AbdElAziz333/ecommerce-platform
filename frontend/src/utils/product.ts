import type {ImageDto, OptionValues} from "../types/productTypes.ts";

// limits: keep in sync with the backend
export const MAX_VARIANTS = 100
export const MAX_IMAGES = 10
export const MAX_IMAGE_BYTES = 5 * 1024 * 1024
export const IMAGE_TYPES = ["image/jpeg", "image/png", "image/webp"]

export function validateImageFile(file: File): string | null {
    if (!IMAGE_TYPES.includes(file.type)) return `${file.name}: only JPEG, PNG and WebP images are allowed`
    if (file.size > MAX_IMAGE_BYTES) return `${file.name}: image must be at most 5 MB`
    return null
}

// the image shown on product cards
export function primaryImage(images: ImageDto[]): ImageDto | undefined {
    return images.find((i) => i.primary) ?? images[0]
}

// images of the selected variant first, then the ones that belong to the whole product
export function imagesForVariant(images: ImageDto[], variantId: number | null): ImageDto[] {
    const specific = images.filter((i) => i.variantId !== null && i.variantId === variantId)
    const general = images.filter((i) => i.variantId === null).sort((a, b) => Number(b.primary) - Number(a.primary))
    return [...specific, ...general]
}

// {Color: "Red", Size: "M"} -> "Color: Red, Size: M"
export function optionsLabel(options: OptionValues): string {
    return Object.entries(options).map(([k, v]) => `${k}: ${v}`).join(", ")
}

function requiredText(name: string, max: number) {
    return {
        validate: (value: string) => value.trim() !== "" || `${name} is required`,
        maxLength: {value: max, message: `${name} must be at most ${max} characters`},
    }
}

export const productRules = {
    name: requiredText("Name", 255),
    description: requiredText("Description", 10_000),
    shortDescription: requiredText("Short description", 1_000),
}
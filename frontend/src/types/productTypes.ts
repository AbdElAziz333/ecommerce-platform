export type OptionValues = Record<string, string>

export interface ImageDto {
    id: number
    variantId: number | null // null = shown for the whole product
    url: string
    sortOrder: number
    primary: boolean
}

export interface VariantDto {
    id: number
    sku: string
    price: number
    stockQuantity: number
    optionValues: OptionValues
}

export interface ProductDto {
    id: number
    name: string
    description: string
    shortDescription: string
    slug: string
    priceFrom: number
    variants: VariantDto[]
    images: ImageDto[] // ordered by sortOrder
    createdAt: string // Instant is serialized as an ISO string
}

// the text fields shared by the create and edit forms
export type ProductDetails = Pick<ProductDto, "name" | "description" | "shortDescription">

export interface VariantRequest {
    sku: string
    price: number
    stockQuantity: number
    optionValues: OptionValues
}

export interface CreateProductRequest extends ProductDetails {
    variants: VariantRequest[]
}

export type UpdateProductRequest = Partial<ProductDetails>

export type UpdateVariantRequest = Partial<VariantRequest>
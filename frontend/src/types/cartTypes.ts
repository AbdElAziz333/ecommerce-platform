import type {OptionValues} from "./productTypes.ts";

export interface CartItemDto {
    variantId: number
    productId: number
    name: string
    slug: string
    imageUrl: string | null
    sku: string
    options: OptionValues
    quantity: number
    unitPrice: number
    lineTotal: number
    availableStock: number
    inStock: boolean // availableStock >= quantity
}

export interface CartDto {
    items: CartItemDto[]
    itemCount: number // total quantity
    subtotal: number
}

export interface AddItemRequest {
    variantId: number
    quantity: number
}
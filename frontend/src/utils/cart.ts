import type {CartItemDto} from "../types/cartTypes.ts";

export const MAX_ITEM_QUANTITY = 99 // AddItemRequest / UpdateQuantityRequest on the backend

// the most the customer can ask for: 99, or what is in stock (at least 1 so the stepper never shows 0)
export function maxQuantityFor(item: CartItemDto): number {
    return Math.min(MAX_ITEM_QUANTITY, Math.max(item.availableStock, 1))
}
import {cartServiceApi} from "./api.ts";
import type {AddItemRequest, CartDto} from "../types/cartTypes.ts";

export async function getCart(): Promise<CartDto> {
    return (await cartServiceApi.get("")).data.data
}

export async function getCount(): Promise<number> {
    return (await cartServiceApi.get("/count")).data.data
}

export async function addItemToCart(item: AddItemRequest): Promise<CartDto> {
    return (await cartServiceApi.post("/items", item)).data.data
}

export async function updateQuantity(variantId: number, quantity: number): Promise<CartDto> {
    return (await cartServiceApi.patch(`/items/${variantId}`, {quantity})).data.data
}

export async function removeItemFromCart(variantId: number): Promise<CartDto> {
    return (await cartServiceApi.delete(`/items/${variantId}`)).data.data
}

// moves the guest's items into the user's cart. Called by AuthContext right after login / signup.
export async function mergeGuestCart(): Promise<CartDto> {
    return (await cartServiceApi.post("/merge")).data.data
}
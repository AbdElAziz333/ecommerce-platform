import type {AddressDto, AddressRequest} from "../types/addressTypes.ts";
import {addressServiceApi} from "./api.ts";

// The backend returns all of the user's addresses (max 10), so there is no paging.
export async function getAddresses(): Promise<AddressDto[]> {
    return (await addressServiceApi.get("")).data.data
}

export async function createAddress(request: AddressRequest): Promise<AddressDto> {
    return (await addressServiceApi.post("", request)).data.data
}

export async function updateAddress(id: number, request: AddressRequest): Promise<AddressDto> {
    return (await addressServiceApi.patch(`/${id}`, request)).data.data
}

export async function deleteAddress(id: number): Promise<void> {
    await addressServiceApi.delete(`/${id}`)
}
export const CITIES = ["CAIRO", "EL_BEHEIRA", "ALEXANDRIA", "TANTA"] as const
export type City = (typeof CITIES)[number]

export interface AddressDto {
    id: number
    label: string
    streetLine: string
    city: City
    state: string
    postalCode: string
    defaultShipping: boolean
}

// Same shape for create (POST) and update (PATCH): everything except the id.
export type AddressRequest = Omit<AddressDto, "id">
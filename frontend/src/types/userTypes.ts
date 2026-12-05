export type Role = "CUSTOMER" | "ADMIN"

export const LANGUAGES = ["ARABIC", "ENGLISH", "RUSSIAN", "FRENCH"] as const
export type PreferredLanguage = (typeof LANGUAGES)[number]

// the one user shape the backend returns (login, signup, GET/PATCH /users/current)
export interface User {
    id: number
    firstName: string
    lastName: string
    email: string
    phoneNumber: string
    role: Role
    preferredLanguage: PreferredLanguage
}

export type UpdateUserRequest = Partial<Pick<User, "firstName" | "lastName" | "phoneNumber" | "preferredLanguage">>

export interface UpdatePasswordRequest {
    currentPassword: string
    newPassword: string
}
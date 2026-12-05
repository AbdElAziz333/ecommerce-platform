export interface SignupRequest {
    firstName: string
    lastName: string
    email: string
    password: string
    phoneNumber: string
}

export interface LoginRequest {
    email: string
    password: string
}
import type {LoginRequest, SignupRequest} from "../types/authTypes.ts";
import type {User} from "../types/userTypes.ts";
import {authServiceApi} from "./api.ts";

// The tokens live in httpOnly cookies set by the backend: JavaScript never sees or stores them.
// login and signup return the user, so the app is signed in without a second request.

export async function signup(request: SignupRequest): Promise<User> {
    return (await authServiceApi.post("/signup", request)).data.data
}

export async function login(request: LoginRequest): Promise<User> {
    return (await authServiceApi.post("/login", request)).data.data
}

export async function logout(): Promise<void> {
    await authServiceApi.post("/logout")
}

// called by the 401 interceptor in setupApi.ts
export async function refresh(): Promise<void> {
    await authServiceApi.post("/refresh")
}
import type {UpdatePasswordRequest, UpdateUserRequest, User} from "../types/userTypes.ts";
import {userServiceApi} from "./api.ts";

export async function getCurrentUser(): Promise<User> {
    return (await userServiceApi.get("/current")).data.data
}

export async function updateCurrentUser(request: UpdateUserRequest): Promise<User> {
    return (await userServiceApi.patch("/current", request)).data.data
}

// 204 with fresh cookies: this device stays signed in, other devices are signed out
export async function updateCurrentUserPassword(request: UpdatePasswordRequest): Promise<void> {
    await userServiceApi.put("/current/password", request)
}

// 204: the backend also clears the cookies
export async function deleteCurrentUser(): Promise<void> {
    await userServiceApi.delete("/current")
}
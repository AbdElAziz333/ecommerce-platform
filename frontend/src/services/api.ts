import axios from "axios";

const API_GATEWAY_URL = import.meta.env.VITE_API_GATEWAY_URL

function createApi(path: string) {
    return axios.create({
        baseURL: `${API_GATEWAY_URL}${path}`,
        withCredentials: true,
    })
}

export const authServiceApi = createApi("/api/v1/auth")
export const userServiceApi = createApi("/api/v1/users")
export const addressServiceApi = createApi("/api/v1/addresses")
export const productServiceApi = createApi("/api/v1/products")
export const adminProductServiceApi = createApi("/api/v1/admin/products")
export const orderServiceApi = createApi("/api/v1/orders")
export const adminOrderServiceApi = createApi("/api/v1/admin/orders")
export const cartServiceApi = createApi("/api/v1/cart")
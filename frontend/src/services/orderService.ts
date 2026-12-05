import {adminOrderServiceApi, orderServiceApi} from "./api.ts";
import type {CreateOrderRequest, OrderDto, OrderStatus, OrderSummaryDto} from "../types/orderTypes.ts";

// ---- customer: /api/v1/orders ----

export async function getOrders(page = 0): Promise<OrderSummaryDto[]> {
    return (await orderServiceApi.get("", {params: {page}})).data.data
}

export async function getOrder(id: string): Promise<OrderDto> {
    return (await orderServiceApi.get(`/${id}`)).data.data
}

export async function createOrder(request: CreateOrderRequest): Promise<OrderDto> {
    return (await orderServiceApi.post("", request)).data.data
}

export async function cancelOrder(id: string): Promise<OrderDto> {
    return (await orderServiceApi.post(`/${id}/cancel`)).data.data
}

// ---- admin: /api/v1/admin/orders ----

export async function getAdminOrders(page = 0, status?: OrderStatus): Promise<OrderSummaryDto[]> {
    return (await adminOrderServiceApi.get("", {params: {page, status}})).data.data // axios skips undefined params
}

export async function getAdminOrder(id: string): Promise<OrderDto> {
    return (await adminOrderServiceApi.get(`/${id}`)).data.data
}

export async function updateOrderStatus(id: string, status: OrderStatus): Promise<OrderDto> {
    return (await adminOrderServiceApi.patch(`/${id}/status`, {status})).data.data
}
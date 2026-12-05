import type {OptionValues} from "./productTypes.ts";
import type {AddressDto} from "./addressTypes.ts";

export const PAYMENT_METHODS = ["VISA", "VODAFONE_CASH"] as const
export type PaymentMethod = (typeof PAYMENT_METHODS)[number]

// must match the backend enum exactly (note the double L in CANCELLED)
export const ORDER_STATUSES = ["PENDING", "CONFIRMED", "SHIPPED", "DELIVERED", "CANCELLED"] as const
export type OrderStatus = (typeof ORDER_STATUSES)[number]

// mirrors OrderStatus.canMoveTo() on the backend
export const ORDER_TRANSITIONS: Record<OrderStatus, OrderStatus[]> = {
    PENDING: ["CONFIRMED", "CANCELLED"],
    CONFIRMED: ["SHIPPED", "CANCELLED"],
    SHIPPED: ["DELIVERED"],
    DELIVERED: [],
    CANCELLED: [],
}

export type PaymentStatus = "PENDING" | "PAID" | "FAILED" | "REFUNDED"

// the part of an address that is copied onto an order
export type ShippingAddress = Pick<AddressDto, "streetLine" | "city" | "state" | "postalCode">

export interface OrderItemDto {
    variantId: number
    productId: number
    productName: string
    sku: string
    options: OptionValues
    quantity: number
    unitPrice: number
    lineTotal: number
}

export interface OrderSummaryDto {
    id: string
    orderNumber: string
    status: OrderStatus
    paymentStatus: PaymentStatus
    totalAmount: number
    createdAt: string
}

export interface OrderDto extends OrderSummaryDto {
    paymentMethod: PaymentMethod
    shippingAddress: ShippingAddress
    subtotal: number
    shippingAmount: number
    notes: string | null
    items: OrderItemDto[]
}

// the order is built from the user's cart on the server, so no items are sent
export interface CreateOrderRequest {
    shippingAddress: ShippingAddress
    paymentMethod: PaymentMethod
    notes?: string
}
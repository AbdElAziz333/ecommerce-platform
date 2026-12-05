import type {
    CreateProductRequest,
    ImageDto,
    ProductDto,
    UpdateProductRequest,
    UpdateVariantRequest,
    VariantRequest
} from "../types/productTypes.ts";
import {adminProductServiceApi, productServiceApi} from "./api.ts";

// ---- public: /api/v1/products ----

export async function getProducts(page = 0): Promise<ProductDto[]> {
    return (await productServiceApi.get("", {params: {page}})).data.data
}

export async function getProductBySlug(slug: string): Promise<ProductDto> {
    return (await productServiceApi.get(`/${slug}`)).data.data
}

// ---- admin: /api/v1/admin/products ----

export async function getAdminProduct(id: number): Promise<ProductDto> {
    return (await adminProductServiceApi.get(`/${id}`)).data.data
}

export async function createProduct(data: CreateProductRequest): Promise<ProductDto> {
    return (await adminProductServiceApi.post("", data)).data.data
}

export async function updateProduct(id: number, data: UpdateProductRequest): Promise<ProductDto> {
    return (await adminProductServiceApi.patch(`/${id}`, data)).data.data
}

export async function deleteProduct(id: number): Promise<void> {
    await adminProductServiceApi.delete(`/${id}`)
}

export async function addVariant(productId: number, data: VariantRequest): Promise<ProductDto> {
    return (await adminProductServiceApi.post(`/${productId}/variants`, data)).data.data
}

export async function updateVariant(productId: number, variantId: number, data: UpdateVariantRequest): Promise<ProductDto> {
    return (await adminProductServiceApi.patch(`/${productId}/variants/${variantId}`, data)).data.data
}

export async function deleteVariant(productId: number, variantId: number): Promise<void> {
    await adminProductServiceApi.delete(`/${productId}/variants/${variantId}`)
}

// ---- admin: images ----

export async function uploadImage(productId: number, file: File, variantId?: number): Promise<ImageDto> {
    const body = new FormData()
    body.append("file", file)

    return (await adminProductServiceApi.post(`/${productId}/images`, body, {
        params: {variantId}, // axios skips undefined params
        headers: {"Content-Type": "multipart/form-data"},
    })).data.data
}

export async function setPrimaryImage(productId: number, imageId: number): Promise<ImageDto> {
    return (await adminProductServiceApi.patch(`/${productId}/images/${imageId}/primary`)).data.data
}

export async function deleteImage(productId: number, imageId: number): Promise<void> {
    await adminProductServiceApi.delete(`/${productId}/images/${imageId}`)
}
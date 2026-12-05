import {isAxiosError} from "axios";

// the backend's ApiResponse.error(message) text if there is one (e.g. "Image limit reached (10)"), otherwise the fallback
export function errorMessage(err: unknown, fallback: string): string {
    if (isAxiosError(err)) {
        const message = err.response?.data?.message
        if (typeof message === "string" && message) return message
    }
    return fallback
}
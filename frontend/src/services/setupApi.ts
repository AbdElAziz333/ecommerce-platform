import type {AxiosInstance, InternalAxiosRequestConfig} from "axios";
import {isAxiosError} from "axios";
import * as apis from "./api.ts";
import {refresh} from "./authService.ts";

// The access cookie is short-lived. When any API call answers 401, this refreshes the session once
// (the refresh cookie is single-use, so concurrent 401s share ONE refresh) and repeats the call.
// If the refresh fails too, the session is really over and the listeners (AuthContext) are told.

type RetryableConfig = InternalAxiosRequestConfig & { _retried?: boolean }

const listeners = new Set<() => void>()
let installed = false
let refreshing: Promise<void> | null = null

export function onSessionExpired(listener: () => void): () => void {
    listeners.add(listener)
    return () => {
        listeners.delete(listener)
    }
}

function refreshOnce(): Promise<void> {
    refreshing ??= refresh().finally(() => {
        refreshing = null
    })
    return refreshing
}

// call once, before the app renders. Covers every axios instance exported by api.ts except the auth one.
export function setupApi() {
    if (installed) return
    installed = true

    const instances = (Object.values(apis) as unknown[]).filter(
        (value): value is AxiosInstance =>
            typeof value === "function" && "interceptors" in value && value !== apis.authServiceApi,
    )

    for (const api of instances) {
        api.interceptors.response.use(undefined, async (error: unknown) => {
            if (!isAxiosError(error) || error.response?.status !== 401 || !error.config) throw error

            const config = error.config as RetryableConfig
            if (config._retried) throw error
            config._retried = true

            try {
                await refreshOnce()
            } catch {
                listeners.forEach((listener) => listener())
                throw error
            }
            return api(config)
        })
    }
}
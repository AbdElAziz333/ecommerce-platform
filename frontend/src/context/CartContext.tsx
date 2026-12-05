import {createContext, type ReactNode, useContext, useEffect, useMemo, useState} from "react";
import {useAuth} from "./AuthContext.tsx";
import {getCount} from "../services/cartService.ts";

// Only the number of items, for the badge in the top bar. The cart itself is loaded by the cart page.
// Anything that changes the cart (cart page, "add to cart") calls setItemCount with the new total.

interface CartContextType {
    itemCount: number
    setItemCount: (count: number) => void
}

const CartContext = createContext<CartContextType | undefined>(undefined)

export function CartProvider({children}: { children: ReactNode }) {
    const {user, loading} = useAuth()
    const [itemCount, setItemCount] = useState(0)
    const userId = user?.id ?? null

    // reload when the identity changes (login, logout), once the session check has finished
    useEffect(() => {
        if (loading) return
        let cancelled = false

        getCount()
            .then((count) => !cancelled && setItemCount(count))
            .catch(() => !cancelled && setItemCount(0))

        return () => {
            cancelled = true
        }
    }, [userId, loading])

    const value = useMemo(() => ({itemCount, setItemCount}), [itemCount])

    return <CartContext.Provider value={value}>{children}</CartContext.Provider>
}

export function useCartCount() {
    const context = useContext(CartContext)
    if (!context) throw new Error("useCartCount must be used within a CartProvider")
    return context
}
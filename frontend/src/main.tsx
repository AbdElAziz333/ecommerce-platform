import {StrictMode} from 'react'
import {createRoot} from 'react-dom/client'
import {RouterProvider} from 'react-router-dom'
import {router} from './routes/routes'
import {AuthProvider} from './context/AuthContext'
import {setupApi} from './services/setupApi'
import "./styles/styles.css"
import "./styles/orders.css"
import "./styles/products.css"
import "./styles/auth.css"
import "./styles/cart.css"
import {CartProvider} from "./context/CartContext.tsx";

setupApi() // refresh-on-401 for every API client, before anything is requested

createRoot(document.getElementById('root')!).render(
    <StrictMode>
        <AuthProvider>
            <CartProvider>
                <RouterProvider router={router}/>
            </CartProvider>
        </AuthProvider>
    </StrictMode>
)
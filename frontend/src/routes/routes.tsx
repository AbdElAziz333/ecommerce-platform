import {createBrowserRouter, Navigate} from "react-router-dom";
import NotFoundPage from "../pages/NotFoundPage.tsx";
import CurrentUserPage from "../pages/auth/CurrentUserPage.tsx";
import LoginPage from "../pages/auth/LoginPage.tsx";
import SignupPage from "../pages/auth/SignupPage.tsx";
import ProductsPage from "../pages/product/ProductsPage.tsx";
import ProductPage from "../pages/product/ProductPage.tsx";
import CreateProductPage from "../pages/product/CreateProductPage.tsx";
import EditProductPage from "../pages/product/EditProductPage.tsx";
import CartPage from "../pages/cart/CartPage.tsx";
import OrdersPage from "../pages/order/OrdersPage.tsx";
import OrderPage from "../pages/order/OrderPage.tsx";
import CreateOrderPage from "../pages/order/CreateOrderPage.tsx";
import AddressesPage from "../pages/address/AddressesPage.tsx";
import HomePage from "../pages/HomePage.tsx";
import Layout from "../components/Layout.tsx";
import {PublicRoute} from "./PublicRoute.tsx";
import {ProtectedRoute} from "./ProtectedRoute.tsx";
import {AuthGate} from "./AuthGate.tsx";
import {RequireAdmin} from "./RequireAdmin.tsx";

export const router = createBrowserRouter([
    {
        element: <Layout/>, // the top bar around every page
        errorElement: <NotFoundPage/>,
        children: [
            {path: "/", element: <Navigate to="/home" replace/>},

            // open to everyone, guests and users
            {
                element: <AuthGate/>,
                children: [
                    {path: "/home", element: <HomePage/>},
                    {path: "/products", element: <ProductsPage/>},
                    {path: "/products/:slug", element: <ProductPage/>},
                    {path: "/cart", element: <CartPage/>},
                ],
            },

            // guests only (a signed-in user is sent on)
            {
                element: <PublicRoute/>,
                children: [
                    {path: "/login", element: <LoginPage/>},
                    {path: "/signup", element: <SignupPage/>},
                ],
            },

            // signed-in users
            {
                element: <ProtectedRoute/>,
                children: [
                    {path: "/profile", element: <CurrentUserPage/>},
                    {path: "/addresses", element: <AddressesPage/>},
                    {path: "/checkout", element: <CreateOrderPage/>},
                    {path: "/orders", element: <OrdersPage/>},
                    {path: "/orders/:id", element: <OrderPage/>},

                    // the store owner
                    {
                        element: <RequireAdmin/>,
                        children: [
                            {path: "/admin/products", element: <ProductsPage admin/>},
                            {path: "/admin/products/new", element: <CreateProductPage/>},
                            {path: "/admin/products/:id/edit", element: <EditProductPage/>},
                            {path: "/admin/orders", element: <OrdersPage admin/>},
                            {path: "/admin/orders/:id", element: <OrderPage admin/>},
                        ],
                    },
                ],
            },
        ],
    },
])
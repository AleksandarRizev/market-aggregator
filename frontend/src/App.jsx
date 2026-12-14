import { lazy } from 'react'
import { Route, Routes } from 'react-router-dom'
import Layout from '@/components/layout/Layout'
import RequireAuth from '@/components/layout/RequireAuth'
import { useSessionBootstrap } from '@/hooks/useAuth'

const HomePage = lazy(() => import('@/pages/HomePage'))
const CategoriesPage = lazy(() => import('@/pages/CategoriesPage'))
const CategoryPage = lazy(() => import('@/pages/CategoryPage'))
const ProductPage = lazy(() => import('@/pages/ProductPage'))
const SearchPage = lazy(() => import('@/pages/SearchPage'))
const MarketsPage = lazy(() => import('@/pages/MarketsPage'))
const MarketPage = lazy(() => import('@/pages/MarketPage'))
const PromotionsPage = lazy(() => import('@/pages/PromotionsPage'))
const ShoppingListPage = lazy(() => import('@/pages/ShoppingListPage'))
const LoginPage = lazy(() => import('@/pages/LoginPage'))
const RegisterPage = lazy(() => import('@/pages/RegisterPage'))
const DashboardPage = lazy(() => import('@/pages/DashboardPage'))
const AdminPage = lazy(() => import('@/pages/AdminPage'))
const AboutPage = lazy(() => import('@/pages/AboutPage'))
const NotFoundPage = lazy(() => import('@/pages/NotFoundPage'))

export default function App() {
  useSessionBootstrap()

  return (
    <Routes>
      <Route element={<Layout />}>
        <Route index element={<HomePage />} />
        <Route path="categories" element={<CategoriesPage />} />
        <Route path="categories/:slug" element={<CategoryPage />} />
        <Route path="products/:id" element={<ProductPage />} />
        <Route path="search" element={<SearchPage />} />
        <Route path="markets" element={<MarketsPage />} />
        <Route path="markets/:slug" element={<MarketPage />} />
        <Route path="akcii" element={<PromotionsPage />} />
        <Route path="lista" element={<ShoppingListPage />} />
        <Route path="za-nas" element={<AboutPage />} />
        <Route path="login" element={<LoginPage />} />
        <Route path="register" element={<RegisterPage />} />
        <Route
          path="dashboard"
          element={
            <RequireAuth>
              <DashboardPage />
            </RequireAuth>
          }
        />
        <Route
          path="admin"
          element={
            <RequireAuth adminOnly>
              <AdminPage />
            </RequireAuth>
          }
        />
        <Route path="*" element={<NotFoundPage />} />
      </Route>
    </Routes>
  )
}

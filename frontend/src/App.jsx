import { BrowserRouter, HashRouter, Route, Routes } from 'react-router-dom'
import AppLayout from './components/AppLayout'
import { RequireAdmin, RequireAuth } from './components/ProtectedRoute'
import { AuthProvider } from './context/AuthContext'
import AdminPage from './pages/AdminPage'
import AgentDeskPage from './pages/AgentDeskPage'
import AuthPage from './pages/AuthPage'
import HomePage from './pages/HomePage'
import MessagesPage from './pages/MessagesPage'
import OpsWorkbenchPage from './pages/OpsWorkbenchPage'
import OrdersPage from './pages/OrdersPage'
import ProductDetailPage from './pages/ProductDetailPage'
import ProfilePage from './pages/ProfilePage'
import PublishPage from './pages/PublishPage'
import SupportPage from './pages/SupportPage'
import './App.css'

export default function App() {
  const Router = import.meta.env.MODE === 'desktop' ? HashRouter : BrowserRouter

  return (
    <Router future={{ v7_startTransition: true, v7_relativeSplatPath: true }}>
      <AuthProvider>
        <Routes>
          <Route element={<AppLayout />}>
            <Route path="/" element={<HomePage />} />
            <Route path="/auth" element={<AuthPage />} />
            <Route path="/products/:productId" element={<ProductDetailPage />} />
            <Route
              path="/publish"
              element={
                <RequireAuth>
                  <PublishPage />
                </RequireAuth>
              }
            />
            <Route
              path="/orders"
              element={
                <RequireAuth>
                  <OrdersPage />
                </RequireAuth>
              }
            />
            <Route
              path="/messages"
              element={
                <RequireAuth>
                  <MessagesPage />
                </RequireAuth>
              }
            />
            <Route
              path="/profile"
              element={
                <RequireAuth>
                  <ProfilePage />
                </RequireAuth>
              }
            />
            <Route
              path="/support"
              element={
                <RequireAuth>
                  <SupportPage />
                </RequireAuth>
              }
            />
            <Route
              path="/agent-desk"
              element={
                <RequireAdmin>
                  <AgentDeskPage />
                </RequireAdmin>
              }
            />
            <Route
              path="/ops-workbench"
              element={
                <RequireAdmin>
                  <OpsWorkbenchPage />
                </RequireAdmin>
              }
            />
            <Route
              path="/admin"
              element={
                <RequireAdmin>
                  <AdminPage />
                </RequireAdmin>
              }
            />
          </Route>
        </Routes>
      </AuthProvider>
    </Router>
  )
}

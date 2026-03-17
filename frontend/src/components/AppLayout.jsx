import { useState } from 'react'
import { NavLink, Outlet } from 'react-router-dom'
import { useAuth } from '../context/auth-context'

export default function AppLayout() {
  const { isAuthenticated, isAdmin, user, logout } = useAuth()
  const [loggingOut, setLoggingOut] = useState(false)

  const handleLogout = async () => {
    setLoggingOut(true)
    try {
      await logout()
    } finally {
      setLoggingOut(false)
    }
  }

  return (
    <div className="app-shell">
      <div className="ambient ambient-left" />
      <div className="ambient ambient-right" />
      <header className="topbar">
        <NavLink className="brand" to="/">
          <div className="brand-mark" aria-hidden="true">
            <span>CT</span>
          </div>
          <div className="brand-copy">
            <strong>Campus Trade</strong>
            <span>校园二手交易平台</span>
          </div>
        </NavLink>

        <nav className="nav-links">
          <NavLink to="/">首页</NavLink>
          {isAuthenticated && <NavLink to="/publish">发布商品</NavLink>}
          {isAuthenticated && <NavLink to="/orders">订单中心</NavLink>}
          {isAuthenticated && <NavLink to="/profile">个人信息</NavLink>}
          {isAdmin && <NavLink to="/admin">管理后台</NavLink>}
        </nav>

        <div className="topbar-actions">
          {isAuthenticated ? (
            <>
              <div className="identity-chip">
                <span>{user?.username}</span>
                <small>{isAdmin ? '管理员' : '普通用户'}</small>
              </div>
              <button className="ghost-btn" disabled={loggingOut} onClick={handleLogout} type="button">
                {loggingOut ? '退出中...' : '退出登录'}
              </button>
            </>
          ) : (
            <NavLink className="ghost-btn" to="/auth">
              登录 / 注册
            </NavLink>
          )}
        </div>
      </header>

      <main className="page-container">
        <Outlet />
      </main>
    </div>
  )
}

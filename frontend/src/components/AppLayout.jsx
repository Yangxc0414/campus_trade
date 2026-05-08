import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { NavLink, Outlet, useLocation, useNavigate } from 'react-router-dom'
import { request } from '../api/client'
import { useAuth } from '../context/auth-context'
import { formatDate, notificationTypeLabel, statusClass } from '../lib/format'

function formatUnreadBadge(count) {
  if (count > 99) {
    return '99+'
  }
  return String(count)
}

function notificationIcon(type) {
  switch (type) {
    case 'ORDER_CREATED':
    case 'ORDER_STATUS_CHANGED':
    case 'ORDER_CANCELLED':
      return '📦'
    case 'PRODUCT_APPROVED':
    case 'PRODUCT_REJECTED':
      return '✅'
    case 'REPORT_HANDLED':
    case 'REPORT_SUBMITTED':
      return '🛡️'
    case 'CHAT_MESSAGE':
      return '💬'
    case 'SYSTEM':
      return '⚙️'
    default:
      return '🔔'
  }
}

export default function AppLayout() {
  const navigate = useNavigate()
  const location = useLocation()
  const { isAuthenticated, isAdmin, user, logout } = useAuth()
  const [loggingOut, setLoggingOut] = useState(false)
  const [chatUnreadCount, setChatUnreadCount] = useState(0)
  const [supportUnreadCount, setSupportUnreadCount] = useState(0)
  const [notificationUnreadCount, setNotificationUnreadCount] = useState(0)
  const [notifications, setNotifications] = useState([])
  const [notificationOpen, setNotificationOpen] = useState(false)
  const [notificationLoading, setNotificationLoading] = useState(false)
  const [globalSearchKeyword, setGlobalSearchKeyword] = useState('')
  const notificationPanelRef = useRef(null)
  const shouldPollChatUnread = isAuthenticated && !isAdmin && !location.pathname.startsWith('/messages')

  const loadNotificationCenter = useEffectEvent(async ({ silent = false } = {}) => {
    if (!isAuthenticated) {
      setChatUnreadCount(0)
      setSupportUnreadCount(0)
      setNotificationUnreadCount(0)
      setNotifications([])
      return
    }

    if (!silent) {
      setNotificationLoading(true)
    }

    try {
      const [conversationsResult, supportUnreadResult, notificationsResult, unreadCountResult] = await Promise.allSettled([
        shouldPollChatUnread ? request('/chat/conversations') : Promise.resolve([]),
        request('/support/unread-count'),
        request('/notifications?limit=5'),
        request('/notifications/unread-count'),
      ])

      if (shouldPollChatUnread && conversationsResult.status === 'fulfilled') {
        const nextChatUnreadCount = (conversationsResult.value ?? []).reduce(
          (total, conversation) => total + (conversation.unreadCount ?? 0),
          0,
        )
        setChatUnreadCount(nextChatUnreadCount)
      } else {
        setChatUnreadCount(0)
      }

      if (supportUnreadResult.status === 'fulfilled') {
        setSupportUnreadCount(supportUnreadResult.value?.unreadCount ?? 0)
      } else if (!silent) {
        setSupportUnreadCount(0)
      }

      if (notificationsResult.status === 'fulfilled') {
        setNotifications(notificationsResult.value ?? [])
      } else if (!silent) {
        setNotifications([])
      }

      if (unreadCountResult.status === 'fulfilled') {
        setNotificationUnreadCount(unreadCountResult.value?.unreadCount ?? 0)
      } else if (!silent) {
        setNotificationUnreadCount(0)
      }
    } catch {
      if (!silent) {
        setChatUnreadCount(0)
        setSupportUnreadCount(0)
        setNotifications([])
        setNotificationUnreadCount(0)
      }
    } finally {
      if (!silent) {
        setNotificationLoading(false)
      }
    }
  })

  useEffect(() => {
    if (!isAuthenticated) {
      setNotificationOpen(false)
      setChatUnreadCount(0)
      setSupportUnreadCount(0)
      setNotificationUnreadCount(0)
      setNotifications([])
      return undefined
    }

    loadNotificationCenter()
    const timer = window.setInterval(() => {
      loadNotificationCenter({ silent: true })
    }, 15000)

    return () => window.clearInterval(timer)
  }, [isAuthenticated, shouldPollChatUnread])

  useEffect(() => {
    if (location.pathname === '/') {
      const params = new URLSearchParams(location.search)
      setGlobalSearchKeyword(params.get('keyword') ?? '')
      return
    }

    setGlobalSearchKeyword('')
  }, [location.pathname, location.search])

  useEffect(() => {
    if (!notificationOpen) {
      return undefined
    }

    loadNotificationCenter()

    const handlePointerDown = (event) => {
      if (notificationPanelRef.current && !notificationPanelRef.current.contains(event.target)) {
        setNotificationOpen(false)
      }
    }

    document.addEventListener('mousedown', handlePointerDown)
    return () => document.removeEventListener('mousedown', handlePointerDown)
  }, [notificationOpen])

  const handleLogout = async () => {
    setLoggingOut(true)
    try {
      await logout()
    } finally {
      setLoggingOut(false)
      setNotificationOpen(false)
    }
  }

  const handleGlobalSearchSubmit = (event) => {
    event.preventDefault()
    const params = new URLSearchParams()
    const keyword = globalSearchKeyword.trim()
    if (keyword) {
      params.set('keyword', keyword)
    }
    navigate(`/${params.toString() ? `?${params.toString()}` : ''}`)
  }

  const handleNotificationClick = async (notification) => {
    if (!notification.read) {
      try {
        await request(`/notifications/${notification.notificationId}/read`, { method: 'PUT' })
        setNotifications((current) =>
          current.map((item) =>
            item.notificationId === notification.notificationId
              ? { ...item, read: true, readTime: item.readTime ?? new Date().toISOString() }
              : item,
          ),
        )
        setNotificationUnreadCount((current) => Math.max(current - 1, 0))
      } catch {
        // Keep the unread state unchanged when mark-read fails.
      }
    }

    setNotificationOpen(false)
    navigate(notification.targetPath || '/orders')
  }

  const handleMobileNotificationEntry = () => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
    setNotificationOpen((current) => !current)
  }

  const handleMarkAllRead = async () => {
    try {
      await request('/notifications/read-all', { method: 'PUT' })
      setNotifications((current) =>
        current.map((item) => ({
          ...item,
          read: true,
          readTime: item.readTime ?? new Date().toISOString(),
        })),
      )
      setNotificationUnreadCount(0)
    } catch {
      // Keep the latest visible snapshot when the request fails.
    }
  }

  const latestNotificationTarget = notifications[0]?.targetPath || '/orders'
  const notificationActionLabel = notifications.length > 0 ? '打开最新通知' : '关闭通知'
  const topbarQuickAction = isAuthenticated
    ? isAdmin
      ? location.pathname === '/ops-workbench'
        ? { to: '/admin', label: '管理后台' }
        : { to: '/ops-workbench', label: '值守工作台' }
      : location.pathname === '/publish'
        ? { to: '/orders', label: '查看订单' }
        : { to: '/publish', label: '发布出售/求购' }
    : null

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

        <div className="topbar-center">
          <form className="topbar-search" onSubmit={handleGlobalSearchSubmit}>
            <input
              id="global-search"
              name="globalSearch"
              onChange={(event) => setGlobalSearchKeyword(event.target.value)}
              placeholder="随时搜索商品、教材、型号或关键词"
              type="search"
              value={globalSearchKeyword}
            />
            <button className="primary-btn" type="submit">
              搜索
            </button>
          </form>

          <nav className="nav-links">
            <NavLink to="/">首页</NavLink>
            {isAuthenticated && !isAdmin && <NavLink to="/publish">发布出售/求购</NavLink>}
            {isAuthenticated && <NavLink to="/orders">订单中心</NavLink>}
            {isAuthenticated && !isAdmin && (
              <NavLink className="nav-link-with-badge" to="/messages">
                <span>消息中心</span>
                {chatUnreadCount > 0 && <span className="nav-counter">{formatUnreadBadge(chatUnreadCount)}</span>}
              </NavLink>
            )}
            {isAuthenticated && (
              <NavLink className="nav-link-with-badge" to="/support">
                <span>{isAdmin ? '客服会话' : '联系客服'}</span>
                {supportUnreadCount > 0 && <span className="nav-counter">{formatUnreadBadge(supportUnreadCount)}</span>}
              </NavLink>
            )}
            {isAuthenticated && <NavLink to="/profile">个人信息</NavLink>}
            {isAdmin && <NavLink to="/agent-desk">Agent Desk</NavLink>}
            {isAdmin && <NavLink to="/ops-workbench">工作台</NavLink>}
            {isAdmin && <NavLink to="/admin">管理后台</NavLink>}
          </nav>
        </div>

        <div className="topbar-actions">
          {isAuthenticated ? (
            <>
              {topbarQuickAction && (
                <NavLink className="primary-btn topbar-cta" to={topbarQuickAction.to}>
                  {topbarQuickAction.label}
                </NavLink>
              )}

              <div className="notification-shell" ref={notificationPanelRef}>
                <button
                  aria-expanded={notificationOpen}
                  className="notification-toggle"
                  onClick={() => {
                    const nextOpen = !notificationOpen
                    setNotificationOpen(nextOpen)
                  }}
                  type="button"
                >
                  <span>通知</span>
                  {notificationUnreadCount > 0 && (
                    <span className="notification-badge">{formatUnreadBadge(notificationUnreadCount)}</span>
                  )}
                </button>

                {notificationOpen && <div className="notification-backdrop" onClick={() => setNotificationOpen(false)} />}

                {notificationOpen && (
                  <div className="notification-panel panel inset">
                    <div className="notification-panel-head">
                      <div>
                        <strong>通知中心</strong>
                        <small>订单动态、商品审核、举报处理等系统通知</small>
                      </div>
                      {notificationUnreadCount > 0 && (
                        <button className="text-link" onClick={handleMarkAllRead} type="button">
                          全部已读
                        </button>
                      )}
                    </div>

                    <div className="summary-strip notification-summary">
                      <span>未读通知 {notificationUnreadCount}</span>
                      <span>最近展示 {notifications.length} 条</span>
                    </div>

                    {notificationLoading ? (
                      <div className="empty-note">通知加载中...</div>
                    ) : notifications.length > 0 ? (
                      <div className="notification-list">
                        {notifications.map((notification) => (
                          <button
                            className={notification.read ? 'notification-item' : 'notification-item unread'}
                            key={notification.notificationId}
                            onClick={() => handleNotificationClick(notification)}
                            type="button"
                          >
                            <div className="notification-item-left">
                              <span className={`notification-icon ${statusClass(notification.notificationType)}`}>
                                {notificationIcon(notification.notificationType)}
                              </span>
                              <div className="notification-item-content">
                                <div className="notification-item-top">
                                  <strong>{notification.title}</strong>
                                  {!notification.read && <span className="notification-dot" />}
                                </div>
                                <p>{notification.content}</p>
                                <small>{formatDate(notification.createTime)}</small>
                              </div>
                            </div>
                          </button>
                        ))}
                      </div>
                    ) : (
                      <div className="empty-note">
                        <div className="notification-empty-icon">🔔</div>
                        <p>当前没有新的通知</p>
                        <small>订单动态、审核结果、举报处理等消息会在这里展示</small>
                      </div>
                    )}

                    <div className="notification-panel-actions">
                      <button
                        className="ghost-btn"
                        onClick={() => {
                          setNotificationOpen(false)
                          if (notifications.length > 0) {
                            navigate(latestNotificationTarget)
                          }
                        }}
                        type="button"
                      >
                        {notificationActionLabel}
                      </button>
                    </div>
                  </div>
                )}
              </div>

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

      {isAuthenticated && (
        <nav className="mobile-tabbar">
          <NavLink end to="/">
            <span>首页</span>
          </NavLink>
          {!isAdmin && <NavLink to="/publish">发布</NavLink>}
          {isAdmin && <NavLink to="/ops-workbench">工作台</NavLink>}
          {!isAdmin && (
            <NavLink className="mobile-tabbar-link" to="/messages">
              <span>消息</span>
              {chatUnreadCount > 0 && <span className="nav-counter">{formatUnreadBadge(chatUnreadCount)}</span>}
            </NavLink>
          )}
          {isAdmin && (
            <NavLink className="mobile-tabbar-link" to="/support">
              <span>客服</span>
              {supportUnreadCount > 0 && <span className="nav-counter">{formatUnreadBadge(supportUnreadCount)}</span>}
            </NavLink>
          )}
          <button className={notificationOpen ? 'mobile-tabbar-link active' : 'mobile-tabbar-link'} onClick={handleMobileNotificationEntry} type="button">
            <span>通知</span>
            {notificationUnreadCount > 0 && <span className="nav-counter">{formatUnreadBadge(notificationUnreadCount)}</span>}
          </button>
          <NavLink to="/orders">订单</NavLink>
          <NavLink to="/profile">我的</NavLink>
        </nav>
      )}
    </div>
  )
}

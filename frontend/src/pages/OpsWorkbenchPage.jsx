import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import {
  isArchivedHotProduct,
  isArchivedNotification,
  isArchivedSupportConversation,
  splitArchivedRecords,
} from '../lib/demoRecords'
import { formatDate, formatPrice, notificationTypeLabel } from '../lib/format'

const WORKBENCH_HOT_PRODUCT_LIMIT = 10

const workbenchShortcuts = [
  {
    to: '/support',
    title: '客服会话',
    description: '优先查看用户最新反馈、未读消息和 AI 接待中的会话。',
  },
  {
    to: '/agent-desk',
    title: 'Agent Desk',
    description: '用对话方式查看当前待办，并把举报审核、商品审核、洞察分析和 Oracle 检索交给对应 agent。',
  },
  {
    to: '/orders',
    title: '订单中心',
    description: '联动核对支付状态、异常订单和需要人工跟进的交易。',
  },
  {
    to: '/admin',
    title: '网页管理后台',
    description: '保留原有后台页面，适合继续做商品审核、举报处理和维护设置。',
  },
  {
    to: '/profile',
    title: '个人信息',
    description: '查看管理员账号信息、安全设置和最近登录记录。',
  },
]

function MetricCard({ label, value, hint }) {
  return (
    <div className="stat-card ops-metric-card ops-workbench-metric-card">
      <span>{label}</span>
      <strong>{value}</strong>
      <small>{hint}</small>
    </div>
  )
}

function SectionEmptyState({ text }) {
  return <div className="empty-note ops-workbench-empty">{text}</div>
}

export default function OpsWorkbenchPage() {
  const { user } = useAuth()
  const [dashboard, setDashboard] = useState(null)
  const [supportConversations, setSupportConversations] = useState([])
  const [supportUnreadCount, setSupportUnreadCount] = useState(0)
  const [notifications, setNotifications] = useState([])
  const [hotProducts, setHotProducts] = useState([])
  const [notices, setNotices] = useState([])
  const [loading, setLoading] = useState(true)
  const [refreshing, setRefreshing] = useState(false)
  const [manualReloadKey, setManualReloadKey] = useState(0)
  const [showArchivedRecords, setShowArchivedRecords] = useState(false)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const supportUnreadBaselineRef = useRef(null)

  const loadWorkbench = useEffectEvent(async ({ silent = false } = {}) => {
    if (silent) {
      setRefreshing(true)
    } else {
      setLoading(true)
    }

    const results = await Promise.allSettled([
      request('/admin/dashboard'),
      request('/support/conversations'),
      request('/support/unread-count'),
      request('/notifications?limit=6'),
      request('/admin/stats/hot-products'),
      request('/notices'),
    ])

    const [
      dashboardResult,
      conversationsResult,
      unreadCountResult,
      notificationsResult,
      hotProductsResult,
      noticesResult,
    ] = results

    const errors = []

    if (dashboardResult.status === 'fulfilled') {
      setDashboard(dashboardResult.value)
    } else {
      errors.push(dashboardResult.reason)
    }

    if (conversationsResult.status === 'fulfilled') {
      const queue = [...(conversationsResult.value ?? [])]
        .sort((left, right) => {
          const unreadDelta = (right.unreadCount ?? 0) - (left.unreadCount ?? 0)
          if (unreadDelta !== 0) {
            return unreadDelta
          }
          return new Date(right.lastMessageTime || right.createTime).getTime() - new Date(left.lastMessageTime || left.createTime).getTime()
        })

      setSupportConversations(queue)
    } else {
      errors.push(conversationsResult.reason)
    }

    if (unreadCountResult.status === 'fulfilled') {
      setSupportUnreadCount(unreadCountResult.value?.unreadCount ?? 0)
    } else {
      errors.push(unreadCountResult.reason)
    }

    if (notificationsResult.status === 'fulfilled') {
      setNotifications(notificationsResult.value ?? [])
    } else {
      errors.push(notificationsResult.reason)
    }

    if (hotProductsResult.status === 'fulfilled') {
      setHotProducts(hotProductsResult.value ?? [])
    } else {
      errors.push(hotProductsResult.reason)
    }

    if (noticesResult.status === 'fulfilled') {
      const nextNotices = [...(noticesResult.value ?? [])]
        .sort((left, right) => {
          const leftTime = new Date(left.updatedTime || left.createdTime).getTime()
          const rightTime = new Date(right.updatedTime || right.createdTime).getTime()
          return rightTime - leftTime
        })
        .slice(0, 4)

      setNotices(nextNotices)
    } else {
      errors.push(noticesResult.reason)
    }

    if (errors.length === results.length) {
      setFeedback({ type: 'danger', text: errors[0]?.message ?? '工作台数据加载失败，请稍后重试。' })
    } else if (!silent) {
      setFeedback({ type: '', text: '' })
    }

    if (silent) {
      setRefreshing(false)
    } else {
      setLoading(false)
    }
  })

  useEffect(() => {
    loadWorkbench()
  }, [manualReloadKey])

  useEffect(() => {
    const timer = window.setInterval(() => {
      loadWorkbench({ silent: true })
    }, 30000)

    return () => window.clearInterval(timer)
  }, [])

  useEffect(() => {
    if (supportUnreadBaselineRef.current == null) {
      supportUnreadBaselineRef.current = supportUnreadCount
      return
    }

    if (supportUnreadCount > supportUnreadBaselineRef.current && window.desktopShell?.notify) {
      const delta = supportUnreadCount - supportUnreadBaselineRef.current
      const title = delta > 1 ? '工作台有新的待处理消息' : '工作台收到一条新消息'
      const body = `当前共有 ${supportUnreadCount} 条未读客服消息，请优先查看客服会话。`
      window.desktopShell.notify(title, body)
    }

    supportUnreadBaselineRef.current = supportUnreadCount
  }, [supportUnreadCount])

  const { visible: activeSupportConversations, archived: archivedSupportConversations } = splitArchivedRecords(
    supportConversations,
    isArchivedSupportConversation,
  )
  const { visible: activeNotifications, archived: archivedNotifications } = splitArchivedRecords(
    notifications,
    isArchivedNotification,
  )
  const { visible: activeHotProducts, archived: archivedHotProducts } = splitArchivedRecords(
    hotProducts,
    isArchivedHotProduct,
  )
  const archivedWorkbenchCount =
    archivedSupportConversations.length + archivedNotifications.length + archivedHotProducts.length
  const displayedSupportConversations = (showArchivedRecords ? supportConversations : activeSupportConversations).slice(0, 6)
  const displayedNotifications = showArchivedRecords ? notifications : activeNotifications
  const hotProductPool = showArchivedRecords ? hotProducts : activeHotProducts
  const displayedHotProducts = hotProductPool.slice(0, WORKBENCH_HOT_PRODUCT_LIMIT)
  const hiddenHotProductCount = Math.max(hotProductPool.length - displayedHotProducts.length, 0)

  const metrics = [
    ['平台用户', dashboard?.userCount ?? '--', '当前已注册账号总数'],
    ['商品总数', dashboard?.productCount ?? '--', '含在售、待审和历史商品'],
    ['待审商品', dashboard?.pendingProductCount ?? '--', '适合优先转到网页后台处理'],
    ['待处理举报', dashboard?.pendingReportCount ?? '--', '建议和客服会话、订单异常联动查看'],
    ['客服未读', supportUnreadCount, '工作台会按未读优先排序客服队列'],
    ['累计成交额', dashboard ? formatPrice(dashboard.totalTradeAmount) : '--', '按当前后端真实交易数据统计'],
  ]

  return (
    <section className="page-stack ops-workbench-page">
      <section className="panel ops-page-hero ops-workbench-hero-page">
        <div className="ops-page-copy ops-workbench-copy">
          <div>
            <p className="eyebrow">运营工作台</p>
            <h1>管理员 / 客服专用工作台</h1>
            <p className="panel-copy">
              这一页是桌面客户端和网页预览共用的工作台入口。原来的网页管理后台依旧保留在
              <code> /admin </code>
              ，而桌面端会优先打开这里，把客服、订单、通知和运营概览集中到一个更适合值守的界面里。
            </p>
          </div>

          <div className="summary-strip">
            <span>当前账号 {user?.username ?? '--'}</span>
            <span>工作台每 30 秒自动刷新</span>
            <span>{window.desktopShell?.isDesktop ? '已启用桌面提醒' : '当前为网页预览模式'}</span>
          </div>

          <div className="ops-shortcut-grid ops-workbench-shortcuts">
            {workbenchShortcuts.map((item) => (
              <Link className="ops-shortcut-card" key={item.to} to={item.to}>
                <strong>{item.title}</strong>
                <p>{item.description}</p>
              </Link>
            ))}
          </div>
        </div>

        <div className="ops-metric-grid ops-workbench-metrics">
          {metrics.map(([label, value, hint]) => (
            <MetricCard hint={hint} key={label} label={label} value={value} />
          ))}
        </div>
      </section>

      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <section className="ops-workbench-toolbar panel inset">
        <div>
          <p className="eyebrow">运行状态</p>
          <h2>工作台总览</h2>
          <p className="panel-copy">左边优先处理客服与通知，右边快速看到热销商品和当前公告。网页后台仍可继续承担复杂审核与维护操作。</p>
        </div>
        <div className="action-row">
          <span className="summary-pill">{loading ? '首次加载中' : '已完成首次加载'}</span>
          <span className="summary-pill">{refreshing ? '后台刷新中' : '自动刷新开启'}</span>
          {archivedWorkbenchCount > 0 && (
            <span className="summary-pill">
              {showArchivedRecords ? `已展开 ${archivedWorkbenchCount} 条归档联调记录` : `默认已折叠 ${archivedWorkbenchCount} 条归档联调记录`}
            </span>
          )}
          {archivedWorkbenchCount > 0 && (
            <button className="ghost-btn" onClick={() => setShowArchivedRecords((current) => !current)} type="button">
              {showArchivedRecords ? '隐藏归档记录' : `显示归档记录（${archivedWorkbenchCount}）`}
            </button>
          )}
          <button className="ghost-btn" onClick={() => setManualReloadKey((current) => current + 1)} type="button">
            立即刷新
          </button>
        </div>
      </section>

      {loading ? (
        <div className="panel loading-state">工作台数据加载中...</div>
      ) : (
        <section className="ops-workbench-grid">
          <div className="panel ops-workbench-card">
            <div className="section-header section-header-wrap">
              <div>
                <p className="eyebrow">客服队列</p>
                <h2>客服优先队列</h2>
                <p className="panel-copy">默认把未读多、最近有新消息的会话排在前面，方便客服值守时先处理最紧急的问题。</p>
              </div>
              <div className="summary-strip">
                <span>未读 {supportUnreadCount}</span>
                <span>展示 {displayedSupportConversations.length} 条</span>
              </div>
            </div>

            {displayedSupportConversations.length > 0 ? (
              <div className="ops-workbench-list">
                {displayedSupportConversations.map((conversation) => (
                  <Link className="ops-workbench-list-item" key={conversation.conversationId} to="/support">
                    <div className="ops-workbench-list-head">
                      <strong>{conversation.requesterName}</strong>
                      <div className="summary-strip">
                        <span className="summary-pill">{conversation.aiAssistantEnabled ? 'AI 优先' : '人工优先'}</span>
                        {conversation.unreadCount > 0 && <span className="summary-pill">{conversation.unreadCount} 条未读</span>}
                      </div>
                    </div>
                    <p>{conversation.lastMessagePreview || '会话已创建，等待新消息。'}</p>
                    <small>最近更新 {formatDate(conversation.lastMessageTime || conversation.createTime)}</small>
                  </Link>
                ))}
              </div>
            ) : (
              <SectionEmptyState text={archivedSupportConversations.length > 0 && !showArchivedRecords ? '当前仅剩归档联调客服会话，点击“显示归档记录”后可继续查看历史样例。' : '当前没有待展示的客服会话。'} />
            )}
          </div>

          <div className="panel ops-workbench-card">
            <div className="section-header section-header-wrap">
              <div>
                <p className="eyebrow">System Feed</p>
                <h2>系统通知</h2>
                <p className="panel-copy">这里展示订单动态、审核结果和举报处理结果，适合值守时快速跳转到对应页面。</p>
              </div>
              <div className="summary-strip">
                <span>最近 {displayedNotifications.length} 条</span>
              </div>
            </div>

            {displayedNotifications.length > 0 ? (
              <div className="ops-workbench-list">
                {displayedNotifications.map((notification) => (
                  <Link className={notification.read ? 'ops-workbench-list-item' : 'ops-workbench-list-item unread'} key={notification.notificationId} to={notification.targetPath || '/orders'}>
                    <div className="ops-workbench-list-head">
                      <strong>{notification.title}</strong>
                      <span className="status-pill info">{notificationTypeLabel(notification.notificationType)}</span>
                    </div>
                    <p>{notification.content}</p>
                    <small>{formatDate(notification.createTime)}</small>
                  </Link>
                ))}
              </div>
            ) : (
              <SectionEmptyState text={archivedNotifications.length > 0 && !showArchivedRecords ? '当前仅剩归档联调通知，点击“显示归档记录”后可继续查看历史样例。' : '当前没有新的系统通知。'} />
            )}
          </div>

          <div className="panel ops-workbench-card">
            <div className="section-header section-header-wrap">
              <div>
                <p className="eyebrow">热销动态</p>
                <h2>热销商品</h2>
                <p className="panel-copy">直接复用后端统计能力，快速看到近期更热的商品，后续可继续去网页后台查看更完整分析。</p>
              </div>
              <Link className="ghost-btn" to="/admin">
                打开网页后台
              </Link>
            </div>

            {displayedHotProducts.length > 0 ? (
              <div className="ops-workbench-list ops-workbench-ranking-list">
                {displayedHotProducts.map((item, index) => (
                  <div className="ops-workbench-list-item ops-workbench-ranking-item" key={`${item.id}-${item.name}`}>
                    <div className="ops-workbench-ranking-index">{index + 1}</div>
                    <div className="ops-workbench-ranking-main">
                      <strong>{item.name}</strong>
                      <p>成交热度 {item.count ?? 0} 笔</p>
                    </div>
                  </div>
                ))}
              </div>
            ) : (
              <SectionEmptyState text={archivedHotProducts.length > 0 && !showArchivedRecords ? '当前仅剩归档联调商品，点击“显示归档记录”后可继续查看历史样例。' : '当前还没有可展示的热销商品数据。'} />
            )}
            {hiddenHotProductCount > 0 && (
              <div className="action-row">
                <span className="summary-pill">默认展示前 {WORKBENCH_HOT_PRODUCT_LIMIT} 条</span>
                <Link className="ghost-btn" to="/admin">
                  查看更多（{hiddenHotProductCount}）
                </Link>
              </div>
            )}
          </div>

          <div className="panel ops-workbench-card">
            <div className="section-header section-header-wrap">
              <div>
                <p className="eyebrow">Notice Board</p>
                <h2>公告与维护提醒</h2>
                <p className="panel-copy">保留最近更新的公告内容，桌面端值守时可以随手确认当前对外展示的信息是否需要调整。</p>
              </div>
              <div className="summary-strip">
                <span>展示 {notices.length} 条</span>
              </div>
            </div>

            {notices.length > 0 ? (
              <div className="ops-workbench-list">
                {notices.map((notice) => (
                  <div className="ops-workbench-list-item" key={notice.noticeId}>
                    <div className="ops-workbench-list-head">
                      <strong>{notice.title}</strong>
                      <div className="summary-strip">
                        <span className="summary-pill">{notice.noticeType === 'MAINTENANCE' ? '维护通知' : '平台公告'}</span>
                        {notice.pinned && <span className="summary-pill">置顶</span>}
                      </div>
                    </div>
                    <p>{notice.content}</p>
                    <small>最近更新 {formatDate(notice.updatedTime || notice.createdTime)}</small>
                  </div>
                ))}
              </div>
            ) : (
              <SectionEmptyState text="当前没有可展示的公告内容。" />
            )}
          </div>
        </section>
      )}
    </section>
  )
}

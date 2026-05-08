import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { request } from '../api/client'
import ActionModal from '../components/ActionModal'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { formatDate, formatPrice, orderLogActionLabel, statusClass } from '../lib/format'

const STATUS_OPTIONS = ['全部', '待支付', '已支付', '已完成', '已取消']

const ADMIN_SHORTCUTS = [
  {
    to: '/support',
    title: '客服会话',
    description: '联动查看退款沟通、异常订单和人工跟进中的会话。',
  },
  {
    to: '/admin',
    title: '管理后台',
    description: '继续处理商品审核、举报处置和系统维护任务。',
  },
  {
    to: '/profile',
    title: '个人信息',
    description: '查看管理员账号资料、安全设置和最近登录情况。',
  },
]

const ORDER_HINTS = {
  buyer: {
    待支付: '请尽快完成支付，超时后系统会自动取消订单并释放库存。',
    已支付: '订单已支付，等待卖家交付或你确认交易完成。',
    已完成: '订单已完成，可以回到商品详情页补充真实评价。',
    已取消: '订单已取消，锁定库存已经自动释放。',
  },
  sales: {
    待支付: '买家还未支付，库存会先被锁定，超时后系统自动释放。',
    已支付: '订单已支付，你可以确认已交付，或处理买家的取消申请。',
    已完成: '订单已完成，时间线会保留完整的状态流转记录。',
    已取消: '订单已取消，可结合时间线回看取消原因与处理时间。',
  },
}

const ACTION_COPY = {
  pay: {
    title: '确认支付当前订单',
    description: '支付后订单会进入履约阶段，卖家会收到订单提醒。',
    confirmLabel: '确认支付',
    tone: 'primary',
  },
  cancel: {
    title: '确认取消当前订单',
    description: '仅待支付订单支持直接取消，锁定库存会立即释放。',
    confirmLabel: '确认取消',
    tone: 'danger',
  },
  'request-cancel': {
    title: '提交取消申请',
    description: '已支付订单不会直接取消，系统会先通知卖家确认退款或线下协商。',
    confirmLabel: '提交申请',
    tone: 'danger',
  },
  complete: {
    title: '确认完成交易',
    description: '请确认你已经收货或当面验货无误，再完成订单。',
    confirmLabel: '确认完成',
    tone: 'primary',
  },
  'seller-delivered': {
    title: '确认已交付给买家',
    description: '系统会提醒买家尽快确认完成，订单最终仍由买家确认收货闭环。',
    confirmLabel: '确认已交付',
    tone: 'primary',
  },
  'approve-cancel': {
    title: '同意当前取消申请',
    description: '同意后订单会被关闭，系统会自动释放当前锁定库存。',
    confirmLabel: '同意取消',
    tone: 'danger',
  },
  'reject-cancel': {
    title: '拒绝当前取消申请',
    description: '拒绝后订单会继续保持已支付状态，建议尽快和买家继续沟通。',
    confirmLabel: '拒绝取消',
    tone: 'primary',
  },
}

function MetricCard({ label, value, hint }) {
  return (
    <div className="stat-card ops-metric-card">
      <span>{label}</span>
      <strong>{value}</strong>
      <small>{hint}</small>
    </div>
  )
}

function ActionButtonContent({ loading, children }) {
  if (!loading) {
    return children
  }
  return (
    <>
      <span aria-hidden="true" className="button-spinner" />
      处理中...
    </>
  )
}

function normalizeFocusOrderId(value) {
  if (!value || !/^\d+$/.test(value)) {
    return null
  }
  return Number(value)
}

function orderMatchesKeyword(order, keyword) {
  if (!keyword) {
    return true
  }

  const haystacks = [
    String(order.orderId),
    order.buyerName,
    order.remark,
    order.items?.map((item) => item.productName).join(' '),
    order.items?.map((item) => item.sellerName).join(' '),
  ]

  return haystacks.some((value) => value?.toLowerCase().includes(keyword))
}

function orderMatchesTime(order, startTime, endTime) {
  if (!startTime && !endTime) {
    return true
  }

  const orderTime = new Date(order.orderTime).getTime()
  if (Number.isNaN(orderTime)) {
    return true
  }

  const startValue = startTime ? new Date(startTime).getTime() : null
  const endValue = endTime ? new Date(endTime).getTime() : null

  if (startValue && orderTime < startValue) {
    return false
  }
  if (endValue && orderTime > endValue) {
    return false
  }
  return true
}

export default function OrdersPage() {
  const { isAdmin } = useAuth()
  const [statusFilter, setStatusFilter] = useState('全部')
  const [keywordFilter, setKeywordFilter] = useState('')
  const [startTime, setStartTime] = useState('')
  const [endTime, setEndTime] = useState('')
  const [buyerOrders, setBuyerOrders] = useState([])
  const [salesOrders, setSalesOrders] = useState([])
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [reloadKey, setReloadKey] = useState(0)
  const [actionOrderId, setActionOrderId] = useState(null)
  const [pendingAction, setPendingAction] = useState(null)
  const [searchParams, setSearchParams] = useSearchParams()
  const orderRefs = useRef(new Map())

  const tab = searchParams.get('tab') === 'sales' ? 'sales' : 'buyer'
  const focusOrderId = normalizeFocusOrderId(searchParams.get('orderId'))
  const [allStatus, pendingStatus, paidStatus, completedStatus, cancelledStatus] = STATUS_OPTIONS

  const loadOrders = useEffectEvent(async () => {
    setLoading(true)
    try {
      const [buyerData, salesData] = await Promise.all([request('/orders/my'), request('/orders/sales')])
      setBuyerOrders(buyerData)
      setSalesOrders(salesData)
      setFeedback((current) => (current.type === 'danger' ? { type: '', text: '' } : current))
    } catch (error) {
      setBuyerOrders([])
      setSalesOrders([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  })

  useEffect(() => {
    loadOrders()
  }, [reloadKey])

  useEffect(() => {
    setStatusFilter(allStatus)
  }, [tab, allStatus])

  useEffect(() => {
    window.scrollTo({ top: 0, behavior: 'smooth' })
  }, [tab, statusFilter, startTime, endTime])

  const handleAction = async (orderId, action) => {
    setActionOrderId(orderId)
    try {
      await request(`/orders/${orderId}/${action}`, { method: 'PUT' })
      setReloadKey((current) => current + 1)
      setFeedback({ type: 'success', text: '订单状态已更新' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionOrderId(null)
      setPendingAction(null)
    }
  }

  const openActionModal = (orderId, action) => {
    setPendingAction({
      orderId,
      action,
      ...(ACTION_COPY[action] ?? {
        title: '确认执行当前操作',
        description: '请确认后继续。',
        confirmLabel: '确认',
        tone: 'primary',
      }),
    })
  }

  const handleTabChange = (nextTab) => {
    const nextParams = new URLSearchParams(searchParams)
    if (nextTab === 'sales') {
      nextParams.set('tab', 'sales')
    } else {
      nextParams.delete('tab')
    }
    setSearchParams(nextParams, { replace: true })
  }

  const clearFocusedOrder = () => {
    const nextParams = new URLSearchParams(searchParams)
    nextParams.delete('orderId')
    setSearchParams(nextParams, { replace: true })
  }

  const clearFilters = () => {
    setKeywordFilter('')
    setStartTime('')
    setEndTime('')
    setStatusFilter(allStatus)
  }

  const sourceOrders = tab === 'buyer' ? buyerOrders : salesOrders
  const normalizedKeyword = keywordFilter.trim().toLowerCase()
  const currentOrders = sourceOrders
    .filter((order) => statusFilter === allStatus || order.orderStatus === statusFilter)
    .filter((order) => orderMatchesKeyword(order, normalizedKeyword))
    .filter((order) => orderMatchesTime(order, startTime, endTime))
    .sort((left, right) => {
      if (!Number.isFinite(focusOrderId)) {
        return 0
      }
      if (left.orderId === focusOrderId) {
        return -1
      }
      if (right.orderId === focusOrderId) {
        return 1
      }
      return 0
    })

  useEffect(() => {
    if (loading || !Number.isFinite(focusOrderId)) {
      return
    }
    const target = orderRefs.current.get(focusOrderId)
    if (target) {
      target.scrollIntoView({ behavior: 'smooth', block: 'center' })
    }
  }, [loading, focusOrderId, tab, statusFilter, currentOrders.length])

  const currentViewLabel = tab === 'buyer' ? '我的购买订单' : '我的卖出订单'
  const pendingCount = sourceOrders.filter((order) => order.orderStatus === pendingStatus).length
  const paidCount = sourceOrders.filter((order) => order.orderStatus === paidStatus).length
  const completedCount = sourceOrders.filter((order) => order.orderStatus === completedStatus).length
  const cancelledCount = sourceOrders.filter((order) => order.orderStatus === cancelledStatus).length
  const totalItemCount = currentOrders.reduce((total, order) => total + (order.items?.length ?? 0), 0)
  const focusedOrder = sourceOrders.find((order) => order.orderId === focusOrderId) || null
  const focusedVisibleOrder = currentOrders.find((order) => order.orderId === focusOrderId) || null
  const focusedOrderVisible = Number.isFinite(focusOrderId) && currentOrders.some((order) => order.orderId === focusOrderId)
  const focusedOrderExists = Number.isFinite(focusOrderId) && sourceOrders.some((order) => order.orderId === focusOrderId)
  const hasActiveFilters = Boolean(normalizedKeyword || startTime || endTime || statusFilter !== allStatus)

  const metrics = [
    ['当前视图', sourceOrders.length, tab === 'buyer' ? '你作为买家的全部订单' : '你作为卖家的全部订单'],
    ['待支付', pendingCount, '适合优先跟进支付和超时订单'],
    ['已支付', paidCount, '已经进入履约阶段的订单'],
    ['已完成', completedCount, '已闭环完成的历史订单'],
    ['已取消', cancelledCount, '可回看取消原因与处理记录'],
    ['筛选结果', currentOrders.length, '当前条件下可见的订单数量'],
  ]

  const renderOrderHint = (order) => {
    if (order.hasPendingCancelRequest) {
      return (
        <p className="order-stage-note">
          {tab === 'buyer' ? '你已提交取消申请，正在等待卖家处理。' : '买家已提交取消申请，请尽快决定是否同意取消。'}
        </p>
      )
    }

    if (order.sellerMarkedDelivered && order.orderStatus === paidStatus) {
      return (
        <p className="order-stage-note">
          {tab === 'buyer' ? '卖家已确认交付，建议你验货后再确认完成。' : '你已确认交付，当前等待买家确认完成。'}
        </p>
      )
    }

    const hint = ORDER_HINTS[tab][order.orderStatus]
    return hint ? <p className="order-stage-note">{hint}</p> : null
  }

  const renderBuyerActions = (order, className = 'action-row') => {
    if (tab !== 'buyer') {
      return null
    }

    if (order.buyerCanPay || order.buyerCanCancel || order.buyerCanRequestCancel || order.buyerCanComplete) {
      return (
        <div className={className}>
          {order.buyerCanPay && (
            <button className="primary-btn" disabled={actionOrderId === order.orderId} onClick={() => openActionModal(order.orderId, 'pay')} type="button">
              <ActionButtonContent loading={actionOrderId === order.orderId}>订单支付</ActionButtonContent>
            </button>
          )}
          {order.buyerCanCancel && (
            <button className="ghost-btn" disabled={actionOrderId === order.orderId} onClick={() => openActionModal(order.orderId, 'cancel')} type="button">
              <ActionButtonContent loading={actionOrderId === order.orderId}>取消订单</ActionButtonContent>
            </button>
          )}
          {order.buyerCanRequestCancel && (
            <button
              className="ghost-btn"
              disabled={actionOrderId === order.orderId}
              onClick={() => openActionModal(order.orderId, 'request-cancel')}
              type="button"
            >
              <ActionButtonContent loading={actionOrderId === order.orderId}>申请取消</ActionButtonContent>
            </button>
          )}
          {order.buyerCanComplete && (
            <button
              className="primary-btn"
              disabled={actionOrderId === order.orderId}
              onClick={() => openActionModal(order.orderId, 'complete')}
              type="button"
            >
              <ActionButtonContent loading={actionOrderId === order.orderId}>确认完成</ActionButtonContent>
            </button>
          )}
        </div>
      )
    }

    if (order.orderStatus === completedStatus) {
      return <small>订单已完成，可以回到商品详情页补充评价。</small>
    }

    if (order.orderStatus === cancelledStatus) {
      return <small>订单取消后，锁定库存会自动释放。</small>
    }

    return null
  }

  const renderSellerActions = (order, className = 'action-row') => {
    if (tab !== 'sales') {
      return null
    }

    if (order.sellerCanMarkDelivered || order.sellerCanApproveCancel || order.sellerCanRejectCancel) {
      return (
        <div className={className}>
          {order.sellerCanMarkDelivered && (
            <button
              className="primary-btn"
              disabled={actionOrderId === order.orderId}
              onClick={() => openActionModal(order.orderId, 'seller-delivered')}
              type="button"
            >
              <ActionButtonContent loading={actionOrderId === order.orderId}>确认已交付</ActionButtonContent>
            </button>
          )}
          {order.sellerCanApproveCancel && (
            <button
              className="ghost-btn"
              disabled={actionOrderId === order.orderId}
              onClick={() => openActionModal(order.orderId, 'approve-cancel')}
              type="button"
            >
              <ActionButtonContent loading={actionOrderId === order.orderId}>同意取消</ActionButtonContent>
            </button>
          )}
          {order.sellerCanRejectCancel && (
            <button
              className="ghost-btn"
              disabled={actionOrderId === order.orderId}
              onClick={() => openActionModal(order.orderId, 'reject-cancel')}
              type="button"
            >
              <ActionButtonContent loading={actionOrderId === order.orderId}>拒绝取消</ActionButtonContent>
            </button>
          )}
        </div>
      )
    }

    if (order.orderStatus === completedStatus) {
      return <small>订单已完成，可在时间线里回看成交与状态流转。</small>
    }

    if (order.orderStatus === cancelledStatus) {
      return <small>订单已取消，可结合日志确认原因与处理时间。</small>
    }

    if (order.sellerMarkedDelivered) {
      return <small>你已经确认过交付，接下来等待买家确认完成即可。</small>
    }

    return null
  }

  const renderOrderActions = (order, className = 'action-row') =>
    tab === 'buyer' ? renderBuyerActions(order, className) : renderSellerActions(order, className)

  return (
    <section className="page-stack orders-page">
      <section className="panel ops-page-hero orders-hero">
        <div className="ops-page-copy">
          <div>
            <p className="eyebrow">{isAdmin ? '订单中心' : '订单系统'}</p>
            <h1>{isAdmin ? '管理员订单工作台' : '订单管理'}</h1>
            <p className="panel-copy">
              {isAdmin
                ? '把订单状态核对、异常订单定位、客服联动和后台入口收进同一个视图里，管理员处理订单时会更顺手。'
                : '这里会展示买卖双方订单、状态流转记录、订单备注以及待支付订单的支付截止时间。'}
            </p>
          </div>

          <div className="summary-strip">
            <span>{currentViewLabel}</span>
            <span>{hasActiveFilters ? '当前已启用筛选' : '当前显示全部订单'}</span>
            <span>商品条目 {totalItemCount}</span>
            {Number.isFinite(focusOrderId) && <span>定位订单 #{focusOrderId}</span>}
          </div>

          {isAdmin ? (
            <div className="ops-shortcut-grid">
              {ADMIN_SHORTCUTS.map((item) => (
                <Link className="ops-shortcut-card" key={item.to} to={item.to}>
                  <strong>{item.title}</strong>
                  <p>{item.description}</p>
                </Link>
              ))}
            </div>
          ) : (
            <div className="panel inset ops-inline-card">
              <p className="eyebrow">使用建议</p>
              <h3>先切换身份，再筛选订单</h3>
              <p className="panel-copy">买家视角更适合完成支付与确认收货，卖家视角更适合处理交付和取消申请。</p>
            </div>
          )}
        </div>

        <div className="ops-metric-grid">
          {metrics.map(([label, value, hint]) => (
            <MetricCard hint={hint} key={label} label={label} value={value} />
          ))}
        </div>
      </section>

      <section className="panel order-workspace">
        <div className="section-header section-header-wrap">
          <div>
            <p className="eyebrow">筛选与定位</p>
            <h2>{isAdmin ? '订单排查面板' : '订单筛选面板'}</h2>
            <p className="panel-copy">先切换买入或卖出视角，再用关键词、时间和状态缩小范围。</p>
          </div>
          <div className="action-row">
            <button className="ghost-btn" onClick={() => setReloadKey((current) => current + 1)} type="button">
              刷新列表
            </button>
            {hasActiveFilters && (
              <button className="ghost-btn" onClick={clearFilters} type="button">
                清空筛选
              </button>
            )}
          </div>
        </div>

        <div className="status-tabs order-mode-tabs">
          <button className={tab === 'buyer' ? 'status-tab active' : 'status-tab'} onClick={() => handleTabChange('buyer')} type="button">
            我购买的
          </button>
          <button className={tab === 'sales' ? 'status-tab active' : 'status-tab'} onClick={() => handleTabChange('sales')} type="button">
            我卖出的
          </button>
        </div>

        <div className="order-filter-grid">
          <label className="order-filter-span-2">
            搜索订单
            <input
              name="orderKeyword"
              onChange={(event) => setKeywordFilter(event.target.value)}
              placeholder="订单号 / 买家 / 商品 / 卖家 / 备注"
              value={keywordFilter}
            />
          </label>
          <label>
            开始时间
            <input
              name="startTime"
              onChange={(event) => setStartTime(event.target.value)}
              placeholder="选择开始日期和时间"
              title="选择开始日期和时间"
              type="datetime-local"
              value={startTime}
            />
          </label>
          <label>
            结束时间
            <input
              name="endTime"
              onChange={(event) => setEndTime(event.target.value)}
              placeholder="选择结束日期和时间"
              title="选择结束日期和时间"
              type="datetime-local"
              value={endTime}
            />
          </label>
        </div>

        <div className="status-tabs order-status-tabs">
          {STATUS_OPTIONS.map((item) => (
            <button className={statusFilter === item ? 'status-tab active' : 'status-tab'} key={item} onClick={() => setStatusFilter(item)} type="button">
              {item}
            </button>
          ))}
        </div>

        <div className="summary-strip">
          <span>{currentViewLabel} {sourceOrders.length} 单</span>
          <span>当前筛选 {currentOrders.length} 单</span>
          <span>待支付 {pendingCount} 单</span>
          <span>已支付 {paidCount} 单</span>
          <span>已完成 {completedCount} 单</span>
          <span>已取消 {cancelledCount} 单</span>
          {normalizedKeyword && <span>搜索：{keywordFilter.trim()}</span>}
          {statusFilter !== allStatus && <span>状态：{statusFilter}</span>}
        </div>
      </section>

      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      {Number.isFinite(focusOrderId) && (
        <div className={`order-focus-banner ${focusedOrderVisible ? 'active' : ''}`}>
          <div>
            <strong>当前定位订单 #{focusOrderId}</strong>
            <p>
              {focusedOrderVisible
                ? '目标订单已被高亮并自动滚动到可视区域。'
                : focusedOrderExists
                  ? '该订单存在，但被当前筛选条件隐藏了。'
                  : '当前视图里没有找到这笔订单。'}
            </p>
            {focusedOrder && (
              <div className="summary-strip order-focus-summary">
                <span>状态：{focusedOrder.orderStatus}</span>
                <span>金额：{formatPrice(focusedOrder.totalPrice)}</span>
                {focusedOrder.expireTime && focusedOrder.orderStatus === pendingStatus && <span>支付截止：{formatDate(focusedOrder.expireTime)}</span>}
                {focusedOrder.remark && <span>备注：{focusedOrder.remark}</span>}
              </div>
            )}
          </div>
          <div className="page-stack order-focus-actions">
            {focusedVisibleOrder && renderOrderActions(focusedVisibleOrder, 'action-row order-focus-action-row')}
            <div className="action-row">
              {!focusedOrderVisible && focusedOrderExists && statusFilter !== allStatus && (
                <button className="ghost-btn" onClick={() => setStatusFilter(allStatus)} type="button">
                  查看全部状态
                </button>
              )}
              <button className="ghost-btn" onClick={clearFocusedOrder} type="button">
                取消定位
              </button>
            </div>
          </div>
        </div>
      )}

      <section className="panel order-results-panel">
        <div className="section-header section-header-wrap">
          <div>
            <p className="eyebrow">订单列表</p>
            <h2>{hasActiveFilters ? '当前筛选结果' : currentViewLabel}</h2>
            <p className="panel-copy">
              {tab === 'buyer'
                ? '买家视角下可以继续完成支付、申请取消或确认完成。'
                : '卖家视角下可以确认已交付，并处理买家的取消申请。'}
            </p>
          </div>
          <div className="summary-strip">
            <span>订单数 {currentOrders.length}</span>
            <span>商品条目 {totalItemCount}</span>
            {Number.isFinite(focusOrderId) && <span>定位 #{focusOrderId}</span>}
          </div>
        </div>

        {loading ? (
          <div className="loading-state">订单加载中...</div>
        ) : currentOrders.length > 0 ? (
          <div className="order-list">
            {currentOrders.map((order) => (
              <article
                className={order.orderId === focusOrderId ? 'order-card focused-order-card' : 'order-card'}
                key={order.orderId}
                ref={(element) => {
                  if (element) {
                    orderRefs.current.set(order.orderId, element)
                  } else {
                    orderRefs.current.delete(order.orderId)
                  }
                }}
              >
                {order.orderId === focusOrderId && <div className="focused-order-marker">当前定位订单</div>}

                <div className="order-header">
                  <div>
                    <h3>订单 #{order.orderId}</h3>
                    <p>
                      买家：{order.buyerName} · 下单时间：{formatDate(order.orderTime)}
                    </p>
                  </div>
                  <div className="order-status">
                    <span className={`status-pill ${statusClass(order.orderStatus)}`}>{order.orderStatus}</span>
                    <strong>{formatPrice(order.totalPrice)}</strong>
                  </div>
                </div>

                <div className="summary-strip">
                  <span>商品数 {order.items.length}</span>
                  {order.expireTime && order.orderStatus === pendingStatus && <span>支付截止：{formatDate(order.expireTime)}</span>}
                  {order.remark && <span>订单备注：{order.remark}</span>}
                  {order.sellerMarkedDelivered && <span>卖家已确认交付</span>}
                  {order.hasPendingCancelRequest && <span>存在取消申请</span>}
                </div>

                <div className="order-items">
                  {order.items.map((item) => (
                    <div className="order-item" key={item.itemId}>
                      <div>
                        <strong>{item.productName}</strong>
                        <p>
                          卖家：{item.sellerName} · 数量：{item.quantity}
                        </p>
                      </div>
                      <div className="order-item-actions">
                        <span>{formatPrice(item.price)}</span>
                        <Link className="text-link" to={`/products/${item.productId}`}>
                          商品详情
                        </Link>
                      </div>
                    </div>
                  ))}
                </div>

                {order.logs?.length > 0 && (
                  <div className="timeline-list compact-timeline">
                    {order.logs.map((log) => (
                      <article className="timeline-item" key={log.logId}>
                        <div className="timeline-head">
                          <strong>{orderLogActionLabel(log.actionType)}</strong>
                          <small>{formatDate(log.createTime)}</small>
                        </div>
                        <p>
                          {log.previousStatus || '初始状态'} → {log.newStatus || '未变更'}
                        </p>
                        <small>{log.operatorName || '系统'} · {log.noteText || '无补充说明'}</small>
                      </article>
                    ))}
                  </div>
                )}

                {renderOrderHint(order)}
                {renderOrderActions(order)}
              </article>
            ))}
          </div>
        ) : (
          <div className="empty-state empty-state-card">
            <h3>{hasActiveFilters ? '没有匹配的订单' : '当前没有对应订单记录'}</h3>
            <p>
              {hasActiveFilters
                ? '可以尝试清空关键词、时间或状态筛选，重新查看完整订单列表。'
                : tab === 'buyer'
                  ? '你还没有买家侧订单，后续下单后会自动出现在这里。'
                  : '你还没有卖家侧订单，成交后会在这里看到对应记录。'}
            </p>
            {hasActiveFilters && (
              <button className="ghost-btn" onClick={clearFilters} type="button">
                清空筛选条件
              </button>
            )}
          </div>
        )}
      </section>

      <ActionModal
        cancelLabel="再想想"
        confirmLabel={pendingAction?.confirmLabel || '确认'}
        description={pendingAction?.description}
        loading={Boolean(pendingAction) && actionOrderId === pendingAction.orderId}
        onClose={() => setPendingAction(null)}
        onConfirm={() => pendingAction && handleAction(pendingAction.orderId, pendingAction.action)}
        open={Boolean(pendingAction)}
        title={pendingAction?.title || '确认执行当前操作'}
        tone={pendingAction?.tone || 'primary'}
      />
    </section>
  )
}

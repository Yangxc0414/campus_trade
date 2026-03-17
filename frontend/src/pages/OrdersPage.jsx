import { useEffect, useEffectEvent, useState } from 'react'
import { Link } from 'react-router-dom'
import FeedbackNotice from '../components/FeedbackNotice'
import { request } from '../api/client'
import { formatDate, formatPrice, statusClass } from '../lib/format'

const statusOptions = ['全部', '待支付', '已支付', '已完成', '已取消']

export default function OrdersPage() {
  const [tab, setTab] = useState('buyer')
  const [statusFilter, setStatusFilter] = useState('全部')
  const [buyerOrders, setBuyerOrders] = useState([])
  const [salesOrders, setSalesOrders] = useState([])
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [reloadKey, setReloadKey] = useState(0)
  const [actionOrderId, setActionOrderId] = useState(null)

  const loadOrders = useEffectEvent(async () => {
    setLoading(true)
    try {
      const [buyerData, salesData] = await Promise.all([request('/orders/my'), request('/orders/sales')])
      setBuyerOrders(buyerData)
      setSalesOrders(salesData)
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
    }
  }

  const currentOrders = (tab === 'buyer' ? buyerOrders : salesOrders).filter(
    (order) => statusFilter === '全部' || order.orderStatus === statusFilter,
  )
  const sourceOrders = tab === 'buyer' ? buyerOrders : salesOrders
  const currentViewLabel = tab === 'buyer' ? '我的购买订单' : '我的出售订单'
  const completedCount = sourceOrders.filter((order) => order.orderStatus === '已完成').length

  return (
    <section className="page-stack">
      <section className="panel">
        <div className="section-header">
          <div>
            <p className="eyebrow">订单系统</p>
            <h1>订单管理</h1>
            <p className="panel-copy">订单列表、状态流转日志和买卖双方操作结果都来自 Oracle 11g 持久化记录，前端只负责清晰展示。</p>
          </div>
          <div className="status-tabs">
            <button
              className={tab === 'buyer' ? 'status-tab active' : 'status-tab'}
              onClick={() => {
                setTab('buyer')
                setStatusFilter('全部')
              }}
              type="button"
            >
              我购买的
            </button>
            <button
              className={tab === 'sales' ? 'status-tab active' : 'status-tab'}
              onClick={() => {
                setTab('sales')
                setStatusFilter('全部')
              }}
              type="button"
            >
              我卖出的
            </button>
          </div>
        </div>

        <div className="status-tabs">
          {statusOptions.map((item) => (
            <button
              className={statusFilter === item ? 'status-tab active' : 'status-tab'}
              key={item}
              onClick={() => setStatusFilter(item)}
              type="button"
            >
              {item}
            </button>
          ))}
        </div>

        <div className="summary-strip">
          <span>{currentViewLabel} {sourceOrders.length} 单</span>
          <span>当前筛选 {currentOrders.length} 单</span>
          <span>已完成 {completedCount} 单</span>
          {statusFilter !== '全部' && <span>状态：{statusFilter}</span>}
        </div>

        <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

        {loading ? (
          <div className="loading-state">订单加载中...</div>
        ) : currentOrders.length > 0 ? (
          <div className="order-list">
            {currentOrders.map((order) => (
              <article className="order-card" key={order.orderId}>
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
                          <strong>{log.actionType}</strong>
                          <small>{formatDate(log.createTime)}</small>
                        </div>
                        <p>
                          {log.previousStatus || '初始状态'} → {log.newStatus || '未变更'}
                        </p>
                        <small>{log.operatorName || '系统'} · {log.noteText || '无说明'}</small>
                      </article>
                    ))}
                  </div>
                )}

                {tab === 'buyer' && (
                  <div className="action-row">
                    {order.orderStatus === '待支付' && (
                      <>
                        <button
                          className="primary-btn"
                          disabled={actionOrderId === order.orderId}
                          onClick={() => handleAction(order.orderId, 'pay')}
                          type="button"
                        >
                          {actionOrderId === order.orderId ? '处理中...' : '订单支付'}
                        </button>
                        <button
                          className="ghost-btn"
                          disabled={actionOrderId === order.orderId}
                          onClick={() => handleAction(order.orderId, 'cancel')}
                          type="button"
                        >
                          取消订单
                        </button>
                      </>
                    )}
                    {order.orderStatus === '已支付' && (
                      <>
                        <button
                          className="primary-btn"
                          disabled={actionOrderId === order.orderId}
                          onClick={() => handleAction(order.orderId, 'complete')}
                          type="button"
                        >
                          {actionOrderId === order.orderId ? '处理中...' : '确认完成'}
                        </button>
                        <button
                          className="ghost-btn"
                          disabled={actionOrderId === order.orderId}
                          onClick={() => handleAction(order.orderId, 'cancel')}
                          type="button"
                        >
                          取消订单
                        </button>
                      </>
                    )}
                    {order.orderStatus === '已完成' && <small>订单已完成，可前往商品详情页填写评价。</small>}
                  </div>
                )}
              </article>
            ))}
          </div>
        ) : (
          <div className="empty-state">当前没有对应订单记录。</div>
        )}
      </section>
    </section>
  )
}

import { useEffect, useEffectEvent, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { imageUrl, request } from '../api/client'
import ActionModal from '../components/ActionModal'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { formatDate, formatPrice, statusClass } from '../lib/format'

export default function ProductDetailPage() {
  const { productId } = useParams()
  const navigate = useNavigate()
  const { isAuthenticated, isAdmin, user } = useAuth()
  const [product, setProduct] = useState(null)
  const [reviews, setReviews] = useState([])
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [reviewForm, setReviewForm] = useState({ rating: 5, comment: '' })
  const [reloadKey, setReloadKey] = useState(0)
  const [actionLoading, setActionLoading] = useState('')
  const [reportModalOpen, setReportModalOpen] = useState(false)
  const [deleteModalOpen, setDeleteModalOpen] = useState(false)
  const [reportReason, setReportReason] = useState('')

  const loadDetail = useEffectEvent(async () => {
    setLoading(true)
    setProduct(null)
    setReviews([])
    try {
      const [detail, reviewData] = await Promise.all([request(`/products/${productId}`), request(`/products/${productId}/reviews`)])
      setProduct(detail)
      setReviews(reviewData)
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  })

  useEffect(() => {
    loadDetail()
  }, [productId, reloadKey])

  if (loading) {
    return <div className="panel loading-state">商品详情加载中...</div>
  }

  if (!product) {
    return <div className="panel empty-state">{feedback.text || '商品不存在'}</div>
  }

  const isOwner = user?.userId === product.seller.userId
  const canShowImage = product.hasImage && ['在售', '已售'].includes(product.status)
  const hasReviewed = reviews.some((review) => review.userId === user?.userId)
  const auditLogs = product.auditLogs ?? []

  const handleBuy = async () => {
    setActionLoading('buy')
    try {
      await request('/orders', {
        method: 'POST',
        body: { productId: Number(productId), quantity: 1 },
      })
      navigate('/orders')
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleDelete = async () => {
    setActionLoading('delete')
    try {
      await request(`/products/${productId}`, { method: 'DELETE' })
      navigate('/')
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
      setDeleteModalOpen(false)
    }
  }

  const handleReport = async () => {
    if (!reportReason.trim()) {
      setFeedback({ type: 'danger', text: '请先填写举报原因' })
      return
    }
    setActionLoading('report')
    try {
      await request(`/products/${productId}/reports`, {
        method: 'POST',
        body: { reason: reportReason.trim() },
      })
      setReportReason('')
      setReportModalOpen(false)
      setFeedback({ type: 'success', text: '举报已提交，等待管理员处理' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleReview = async (event) => {
    event.preventDefault()
    if (!reviewForm.comment.trim()) {
      setFeedback({ type: 'danger', text: '请填写评价内容' })
      return
    }
    setActionLoading('review')
    try {
      await request(`/products/${productId}/reviews`, {
        method: 'POST',
        body: {
          rating: Number(reviewForm.rating),
          comment: reviewForm.comment.trim(),
        },
      })
      setReviewForm({ rating: 5, comment: '' })
      setReloadKey((current) => current + 1)
      setFeedback({ type: 'success', text: '评价已提交' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  return (
    <section className="page-stack">
      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <section className="detail-layout">
        <div className="detail-media panel">
          {canShowImage ? (
            <img className="detail-image" src={imageUrl(product.productId)} alt={product.productName} />
          ) : (
            <div className="detail-placeholder">
              <span>{product.category.categoryName}</span>
              <strong>{product.productName}</strong>
              <p>{product.hasImage ? '当前状态下不开放图片展示' : '暂未上传商品图片'}</p>
            </div>
          )}
        </div>

        <div className="detail-content panel">
          <div className="detail-headline">
            <div>
              <p className="eyebrow">{product.category.categoryName}</p>
              <h1>{product.productName}</h1>
            </div>
            <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
          </div>

          <div className="detail-price">{formatPrice(product.price)}</div>

          <div className="detail-meta-grid">
            <div>
              <span>卖家</span>
              <strong>{product.seller.username}</strong>
            </div>
            <div>
              <span>卖家评分</span>
              <strong>{product.seller.rating.toFixed(1)}</strong>
            </div>
            <div>
              <span>发布时间</span>
              <strong>{formatDate(product.createTime)}</strong>
            </div>
            <div>
              <span>当前审核说明</span>
              <strong>{product.auditComment || '暂无'}</strong>
            </div>
          </div>

          <div className="detail-description">
            <h3>商品描述</h3>
            <p>{product.description || '暂无商品描述'}</p>
          </div>

          <div className="action-row">
            {!isAuthenticated && (
              <Link className="primary-btn" to={`/auth?redirect=/products/${productId}`}>
                登录后购买
              </Link>
            )}

            {isAuthenticated && !isOwner && product.status === '在售' && (
              <button className="primary-btn" disabled={actionLoading === 'buy'} onClick={handleBuy} type="button">
                {actionLoading === 'buy' ? '下单中...' : '立即购买'}
              </button>
            )}

            {isOwner && (
              <>
                <Link className="ghost-btn" to={`/publish?productId=${productId}`}>
                  编辑商品
                </Link>
                <button className="ghost-btn" onClick={() => setDeleteModalOpen(true)} type="button">
                  下架商品
                </button>
              </>
            )}

            {isAdmin && !isOwner && (
              <Link className="ghost-btn" to="/admin">
                前往后台处理
              </Link>
            )}

            {isAuthenticated && !isOwner && (
              <button className="ghost-btn" onClick={() => setReportModalOpen(true)} type="button">
                举报商品
              </button>
            )}
          </div>
        </div>
      </section>

      <section className="review-layout">
        <div className="panel">
          <div className="section-header">
            <div>
              <p className="eyebrow">审核历史</p>
              <h2>商品状态流转</h2>
            </div>
          </div>

          {auditLogs.length > 0 ? (
            <div className="timeline-list">
              {auditLogs.map((log) => (
                <article className="timeline-item" key={log.logId}>
                  <div className="timeline-head">
                    <strong>{log.actionType}</strong>
                    <small>{formatDate(log.createTime)}</small>
                  </div>
                  <p>
                    {log.previousStatus || '初始状态'} → {log.newStatus || '未变更'}
                  </p>
                  <small>{log.operatorName || '系统'} · {log.commentText || '无补充说明'}</small>
                </article>
              ))}
            </div>
          ) : (
            <div className="empty-note">暂无审核历史记录</div>
          )}
        </div>

        <div className="panel">
          <div className="section-header">
            <div>
              <p className="eyebrow">评价系统</p>
              <h2>商品评价</h2>
            </div>
          </div>

          {reviews.length > 0 ? (
            <div className="review-list">
              {reviews.map((review) => (
                <article className="review-card" key={review.reviewId}>
                  <div className="review-head">
                    <strong>{review.username}</strong>
                    <span>{'★'.repeat(review.rating)}</span>
                  </div>
                  <p>{review.comment}</p>
                  <small>{formatDate(review.reviewTime)}</small>
                </article>
              ))}
            </div>
          ) : (
            <div className="empty-note">暂无评价，首个买家可在完成订单后提交评价。</div>
          )}
        </div>

        {isAuthenticated && !isOwner && !hasReviewed && (
          <form className="panel compact-form" onSubmit={handleReview}>
            <div className="section-header">
              <div>
                <p className="eyebrow">评价入口</p>
                <h2>提交评价</h2>
              </div>
            </div>

            <label>
              星级
              <select
                onChange={(event) => setReviewForm((current) => ({ ...current, rating: event.target.value }))}
                value={reviewForm.rating}
              >
                {[5, 4, 3, 2, 1].map((item) => (
                  <option key={item} value={item}>
                    {item} 星
                  </option>
                ))}
              </select>
            </label>

            <label>
              评价内容
              <textarea
                onChange={(event) => setReviewForm((current) => ({ ...current, comment: event.target.value }))}
                rows="4"
                value={reviewForm.comment}
              />
            </label>

            <button className="primary-btn" disabled={actionLoading === 'review'} type="submit">
              {actionLoading === 'review' ? '提交中...' : '提交评价'}
            </button>
          </form>
        )}

        {isAuthenticated && !isOwner && hasReviewed && (
          <div className="panel empty-note">你已经评价过该商品，无需重复提交。</div>
        )}
      </section>

      <ActionModal
        cancelLabel="再想想"
        confirmLabel="确认下架"
        description="下架后商品会变为不可售状态，并从公开商品列表中隐藏。"
        loading={actionLoading === 'delete'}
        onClose={() => setDeleteModalOpen(false)}
        onConfirm={handleDelete}
        open={deleteModalOpen}
        title="确认下架商品"
        tone="danger"
      />

      <ActionModal
        confirmLabel="提交举报"
        description="请描述具体问题，管理员会根据举报内容进行审核处理。"
        loading={actionLoading === 'report'}
        noteLabel="举报原因"
        notePlaceholder="例如：虚假描述、违规信息、恶意刷单等"
        noteValue={reportReason}
        onClose={() => {
          setReportModalOpen(false)
          setReportReason('')
        }}
        onConfirm={handleReport}
        onNoteChange={setReportReason}
        open={reportModalOpen}
        title="举报商品"
        tone="danger"
      />
    </section>
  )
}

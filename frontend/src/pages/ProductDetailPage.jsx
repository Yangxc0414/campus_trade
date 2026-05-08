import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link, useNavigate, useParams } from 'react-router-dom'
import { request } from '../api/client'
import ActionModal from '../components/ActionModal'
import ChatThread from '../components/ChatThread'
import FeedbackNotice from '../components/FeedbackNotice'
import ProductImage from '../components/ProductImage'
import ReputationPanel from '../components/ReputationPanel'
import { useAuth } from '../context/auth-context'
import {
  formatDate,
  formatPrice,
  formatRatingCount,
  formatRatingText,
  formatRatingValue,
  isWantedListingType,
  listingTypeLabel,
  productAuditActionLabel,
  statusClass,
} from '../lib/format'

const defaultReviewForm = {
  descriptionMatchScore: 5,
  communicationScore: 5,
  punctualityScore: 5,
  comment: '',
}

const reviewScoreFields = [
  ['descriptionMatchScore', '描述一致'],
  ['communicationScore', '沟通效率'],
  ['punctualityScore', '履约准时'],
]

function truncateText(text, maxLength = 78) {
  const normalized = text?.replace(/\s+/g, ' ').trim() || ''
  if (!normalized) {
    return ''
  }
  if (normalized.length <= maxLength) {
    return normalized
  }
  return `${normalized.slice(0, maxLength).trim()}...`
}

export default function ProductDetailPage() {
  const { productId } = useParams()
  const navigate = useNavigate()
  const { isAuthenticated, isAdmin, user } = useAuth()
  const chatPanelRef = useRef(null)

  const [product, setProduct] = useState(null)
  const [reviews, setReviews] = useState([])
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [reviewForm, setReviewForm] = useState(() => ({ ...defaultReviewForm }))
  const [reloadKey, setReloadKey] = useState(0)
  const [actionLoading, setActionLoading] = useState('')
  const [reportModalOpen, setReportModalOpen] = useState(false)
  const [deleteModalOpen, setDeleteModalOpen] = useState(false)
  const [reportReason, setReportReason] = useState('')
  const [chatDetail, setChatDetail] = useState(null)
  const [chatLoading, setChatLoading] = useState(false)
  const [contactDraft, setContactDraft] = useState('')
  const [chatDraft, setChatDraft] = useState('')
  const [offerActionKey, setOfferActionKey] = useState('')
  const [canReviewProduct, setCanReviewProduct] = useState(false)
  const [buyQuantity, setBuyQuantity] = useState(1)
  const [orderRemark, setOrderRemark] = useState('')

  const loadDetail = useEffectEvent(async () => {
    setLoading(true)
    setProduct(null)
    setReviews([])
    try {
      const detail = await request(`/products/${productId}`)
      const isWanted = isWantedListingType(detail.listingType)
      const reviewData = isWanted ? [] : await request(`/products/${productId}/reviews`)

      setProduct(detail)
      setCanReviewProduct(Boolean(detail.canReview))
      setBuyQuantity(1)
      setReviews(reviewData)
      setContactDraft(isWanted ? '你好，我可以提供你需要的这类物品，方便聊下细节吗？' : '你好，这个现在还在吗？')
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  })

  const loadChat = useEffectEvent(async () => {
    if (
      !product ||
      product.status !== '在售' ||
      !isAuthenticated ||
      !user ||
      user.userId === product.seller.userId ||
      user.role !== 'USER' ||
      product.seller.role !== 'USER'
    ) {
      setChatDetail(null)
      setChatLoading(false)
      return
    }

    setChatLoading(true)
    try {
      const detail = await request(`/chat/product/${productId}`)
      setChatDetail(detail)
    } catch (error) {
      setChatDetail(null)
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setChatLoading(false)
    }
  })

  useEffect(() => {
    loadDetail()
  }, [productId, reloadKey])

  useEffect(() => {
    if (!product || !isAuthenticated || !user) {
      setChatDetail(null)
      return
    }
    loadChat()
  }, [productId, product, isAuthenticated, user])

  useEffect(() => {
    setCanReviewProduct(Boolean(product?.canReview))
  }, [product])

  useEffect(() => {
    const conversationId = chatDetail?.conversation?.conversationId
    if (!conversationId) {
      return undefined
    }

    const timer = window.setInterval(async () => {
      try {
        const detail = await request(`/chat/conversations/${conversationId}`)
        setChatDetail(detail)
      } catch {
        // Keep the latest successful chat snapshot when polling fails.
      }
    }, 5000)

    return () => window.clearInterval(timer)
  }, [chatDetail?.conversation?.conversationId])

  useEffect(() => {
    if (!product || isWantedListingType(product.listingType)) {
      return
    }
    if (product.singleItem) {
      setBuyQuantity(1)
      return
    }
    if (product.availableQuantity <= 0) {
      setBuyQuantity(1)
      return
    }
    if (buyQuantity > product.availableQuantity) {
      setBuyQuantity(product.availableQuantity)
    }
  }, [product, buyQuantity])

  if (loading) {
    return <div className="panel loading-state">详情加载中...</div>
  }

  if (!product) {
    return <div className="panel empty-state">{feedback.text || '发布内容不存在'}</div>
  }

  const isWanted = isWantedListingType(product.listingType)
  const isOwner = user?.userId === product.seller.userId
  const canShowImage = product.hasImage
  const hasReviewed = reviews.some((review) => review.userId === user?.userId)
  const auditLogs = product.auditLogs ?? []
  const isActiveListing = product.status === '\u5728\u552e'
  const shouldShowChatPanel = isOwner || isActiveListing
  const canContactPublisher = isAuthenticated && !isOwner && !isAdmin && user?.role === 'USER' && product.seller.role === 'USER' && isActiveListing
  const canPurchase = canContactPublisher && !isWanted && isActiveListing && product.availableQuantity > 0
  const showPurchasePanel = canContactPublisher && !isWanted && isActiveListing

  const publisherLabel = isWanted ? '求购方' : '卖家'
  const quantityModeText = product.singleItem
    ? isWanted ? '单件求购' : '单件商品'
    : isWanted ? `求购 ${product.totalQuantity} 件` : `多件商品 · 共 ${product.totalQuantity} 件`
  const availabilityText = isWanted ? `当前求购 ${product.totalQuantity} 件` : `剩余可售 ${product.availableQuantity} 件`
  const contactButtonText = chatDetail ? '查看聊天' : isWanted ? '联系求购方' : '联系卖家'
  const sellerRatingSummary = formatRatingText(product.seller.rating, product.seller.ratingCount, '评分')
  const detailVisualLead = truncateText(
    product.description ||
      (isWanted
        ? '当前暂未提供图片，建议先确认型号、预算区间和交付方式是否匹配。'
        : '当前暂未提供实拍图，可以先结合描述、价格和卖家信誉来判断是否继续沟通。'),
  )
  const detailVisualNotice = product.hasImage
    ? '图片暂时不可用，可以先看价格、库存和卖家信誉。'
    : isWanted
      ? '暂无参考图，建议先判断需求是否匹配，再继续联系。'
      : '暂无实拍图，可以先把成色、数量和交易方式确认清楚。'
  const detailVisualFacts = [
    {
      label: '发布类型',
      value: listingTypeLabel(product.listingType),
      hint: product.category.categoryName,
    },
    {
      label: publisherLabel,
      value: product.seller.username,
      hint: sellerRatingSummary,
    },
    {
      label: isWanted ? '需求数量' : '库存情况',
      value: isWanted ? `${product.totalQuantity} 件` : `${product.availableQuantity} 件可售`,
      hint: product.singleItem
        ? isWanted ? '单件求购' : '单件商品'
        : isWanted
          ? `计划收 ${product.totalQuantity} 件`
          : `已售 ${product.soldQuantity} 件，锁定 ${product.reservedQuantity} 件`,
    },
    {
      label: '发布时间',
      value: formatDate(product.createTime),
      hint: product.auditComment || '当前已通过审核',
    },
  ]
  const detailPlaceholder = (
    <div className="detail-placeholder">
      <div className="detail-placeholder-copy">
        <small>{product.hasImage ? '图片暂时不可用' : isWanted ? '暂未上传参考图' : '暂未上传实拍图'}</small>
        <strong>{product.productName}</strong>
        <p>{detailVisualLead}</p>
      </div>
      <div className="detail-placeholder-footer">
        <span>{listingTypeLabel(product.listingType)}</span>
        <strong>{formatPrice(product.price)}</strong>
      </div>
    </div>
  )

  const consultationEyebrow = isWanted ? '求购咨询' : '商品咨询'
  const auditCommentLabel = '审核说明'
  const reputationEyebrow = isWanted ? '发布者信誉' : '卖家信誉'
  const reputationTitle = `${product.seller.username} 的交易信誉概览`
  const reputationDescription = isWanted
    ? '从历史评价、成交数、取消率和被举报率判断这位发布者的交易稳定性。'
    : '从评价维度、成交数、取消率和被举报率判断这位卖家的交易稳定性。'
  const nextStepHints = canPurchase
    ? [
        '先用聊天确认成色、面交地点和验货方式。',
        product.singleItem ? '确认无误后可以直接下单并尽快完成支付。' : '如果要买多件，先和卖家确认剩余数量是否同步。',
        '交易完成后记得回到订单页确认完成，并补充真实评价。',
      ]
    : canContactPublisher
      ? [
          isWanted ? '先确认你能提供的型号、数量和成色是否匹配这条求购。' : '先通过聊天问清楚成色、时间和交付方式。',
          isWanted ? '谈妥后再约定线下交付或进一步协商价格。' : '如果暂时不下单，也建议先把关键细节确认完整。',
          '遇到明显异常信息时，可以直接发起举报。',
        ]
      : isOwner
        ? [
            '买家或供货方会优先看标题、描述、价格和信誉画像。',
            '如果信息有变化，建议及时更新内容，避免无效沟通。',
            '想继续跟进咨询记录，可以直接去消息中心查看。',
          ]
        : [
            '先浏览关键信息和信誉画像，再决定是否继续操作。',
            '如需继续交易，请先登录并进入对应流程。',
            '遇到异常内容时，可联系管理员或发起举报。',
          ]

  const scrollToChat = () => {
    chatPanelRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }

  const handleBuy = async () => {
    const quantity = product.singleItem ? 1 : Number(buyQuantity)
    if (!Number.isInteger(quantity) || quantity < 1) {
      setFeedback({ type: 'danger', text: '购买数量至少为 1' })
      return
    }
    if (!product.singleItem && quantity > product.availableQuantity) {
      setFeedback({ type: 'danger', text: '购买数量不能超过当前剩余可售数量' })
      return
    }
    setActionLoading('buy')
    try {
      await request('/orders', {
        method: 'POST',
        body: {
          productId: Number(productId),
          quantity,
          remark: orderRemark.trim() || undefined,
        },
      })
      setOrderRemark('')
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
      navigate('/', {
        replace: true,
        state: {
          feedback: {
            type: 'success',
            text: '商品已下架并从公开列表中移除',
          },
        },
      })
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
    const condensedReason = reportReason.trim().replace(/\s+/g, '')
    const meaningfulReason = condensedReason
      .replace(/[?？]/g, '')
      .replace(/[，,。.!！:：;；、~`'"“”‘’()（）[\]{}<>《》…—_\-+/\\|]/g, '')
    if (!meaningfulReason) {
      setFeedback({ type: 'danger', text: '举报原因疑似输入异常，请重新输入明确内容后再提交' })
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
          descriptionMatchScore: Number(reviewForm.descriptionMatchScore),
          communicationScore: Number(reviewForm.communicationScore),
          punctualityScore: Number(reviewForm.punctualityScore),
          comment: reviewForm.comment.trim(),
        },
      })
      setReviewForm({ ...defaultReviewForm })
      setReloadKey((current) => current + 1)
      setFeedback({ type: 'success', text: '评价已提交' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleStartChat = async () => {
    setActionLoading('chat-start')
    try {
      const payload = contactDraft.trim() ? { message: contactDraft.trim() } : {}
      const detail = await request(`/chat/product/${productId}/contact`, {
        method: 'POST',
        body: payload,
      })
      setChatDetail(detail)
      setChatDraft('')
      setFeedback({
        type: 'success',
        text: isWanted ? '已把当前求购信息发给发布者，可以继续沟通你能提供的物品。' : '已把当前商品信息发给卖家，可以继续聊天沟通。',
      })
      scrollToChat()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleSendChatMessage = async (event) => {
    event.preventDefault()
    if (!chatDetail?.conversation?.conversationId || !chatDraft.trim()) {
      setFeedback({ type: 'danger', text: '请输入要发送的消息内容' })
      return
    }
    setActionLoading('chat-message')
    try {
      const detail = await request(`/chat/conversations/${chatDetail.conversation.conversationId}/messages`, {
        method: 'POST',
        body: { message: chatDraft.trim() },
      })
      setChatDetail(detail)
      setChatDraft('')
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleCreateOffer = async (payload) => {
    const conversationId = chatDetail?.conversation?.conversationId
    if (!conversationId) {
      throw new Error('当前聊天会话不存在')
    }

    setOfferActionKey(`create:${conversationId}`)
    try {
      const detail = await request(`/chat/conversations/${conversationId}/offers`, {
        method: 'POST',
        body: payload,
      })
      setChatDetail(detail)
      setFeedback({ type: 'success', text: payload.parentMessageId ? '还价卡已发送' : '报价卡已发送' })
      return detail
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
      throw error
    } finally {
      setOfferActionKey('')
    }
  }

  const handleAcceptOffer = async (messageId) => {
    setOfferActionKey(`accept:${messageId}`)
    try {
      const detail = await request(`/chat/messages/${messageId}/offer/accept`, {
        method: 'PUT',
      })
      setChatDetail(detail)
      setReloadKey((current) => current + 1)
      setFeedback({ type: 'success', text: '议价已确认，订单已生成' })
      return detail
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
      throw error
    } finally {
      setOfferActionKey('')
    }
  }

  const handleRejectOffer = async (messageId) => {
    setOfferActionKey(`reject:${messageId}`)
    try {
      const detail = await request(`/chat/messages/${messageId}/offer/reject`, {
        method: 'PUT',
      })
      setChatDetail(detail)
      setFeedback({ type: 'success', text: '议价已拒绝' })
      return detail
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
      throw error
    } finally {
      setOfferActionKey('')
    }
  }

  return (
    <section className="page-stack">
      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <section className="detail-layout">
        <div className="detail-media panel">
          <div className="detail-media-visual">
            <div className="detail-media-visual-top">
              <span className="summary-pill">{product.category.categoryName}</span>
              <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
            </div>

            {canShowImage ? (
              <ProductImage alt={product.productName} className="detail-image" fallback={detailPlaceholder} productId={product.productId} />
            ) : (
              detailPlaceholder
            )}
          </div>

          <div className="detail-media-caption">
            <div className="detail-media-caption-top">
              <div>
                <p className="eyebrow">{canShowImage ? '图片速览' : '无图也能先判断'}</p>
                <h3>{canShowImage ? '先看图片，再抓住交易重点' : '暂无图片，先看交易重点'}</h3>
                <p className="panel-copy">{detailVisualNotice}</p>
              </div>
              <div className="detail-media-price-chip">
                <small>{isWanted ? '期望价格' : '当前价格'}</small>
                <strong>{formatPrice(product.price)}</strong>
              </div>
            </div>

            <div className="detail-media-facts">
              {detailVisualFacts.map((item) => (
                <div key={item.label}>
                  <span>{item.label}</span>
                  <strong>{item.value}</strong>
                  <small>{item.hint}</small>
                </div>
              ))}
            </div>
        </div>
        </div>

        <div className="detail-content panel">
          <div className="detail-headline">
            <div>
              <p className="eyebrow">{product.category.categoryName}</p>
              <h1>{product.productName}</h1>
            </div>
            <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
          </div>

          <div className="detail-action-card">
            <div className="detail-action-top">
              <div>
                <p className="eyebrow">{isWanted ? '求购核心信息' : '交易核心信息'}</p>
                <div className="detail-price">{formatPrice(product.price)}</div>
                <p className="panel-copy">
                  {isWanted ? '期望价格' : '交易价格'} · {publisherLabel} {product.seller.username} · 历史评分{' '}
                  {formatRatingText(product.seller.rating, product.seller.ratingCount, '评分')} · 发布于 {formatDate(product.createTime)}
                </p>
              </div>
              <div className="detail-action-pills">
                <span className="summary-pill">{listingTypeLabel(product.listingType)}</span>
                <span className="summary-pill">{quantityModeText}</span>
                <span className="summary-pill">{availabilityText}</span>
              </div>
            </div>

            <div className="summary-strip">
              <span>{quantityModeText}</span>
              {!isWanted && <span>已售 {product.soldQuantity} 件</span>}
              {!isWanted && <span>锁定 {product.reservedQuantity} 件</span>}
              <span>审核说明：{product.auditComment || '暂无'}</span>
            </div>

            <div className="detail-decision-strip">
              {nextStepHints.map((item, index) => (
                <div className="detail-decision-item" key={`${product.productId}-next-step-${index}`}>
                  <strong>{index + 1}</strong>
                  <span>{item}</span>
                </div>
              ))}
            </div>

            {showPurchasePanel && (
              <div className="purchase-controls">
                {!product.singleItem && (
                  <label className="purchase-field">
                    购买数量
                    <input
                      max={Math.max(product.availableQuantity, 1)}
                      min="1"
                      name="buyQuantity"
                      onChange={(event) => setBuyQuantity(event.target.value === '' ? '' : Number(event.target.value))}
                      step="1"
                      type="number"
                      value={buyQuantity}
                    />
                  </label>
                )}

                <label className="purchase-remark">
                  订单备注
                  <textarea
                    maxLength="200"
                    name="orderRemark"
                    onChange={(event) => setOrderRemark(event.target.value)}
                    placeholder="例如：今晚 7 点图书馆门口交易"
                    rows="3"
                    value={orderRemark}
                  />
                </label>

                <p className="helper-text">待支付订单超时后会自动取消，并释放当前锁定库存。</p>
                {product.availableQuantity === 0 && <p className="helper-text">当前剩余库存已被其他订单锁定，暂时不能继续下单。</p>}
              </div>
            )}

            {isWanted && (
              <p className="helper-text">当前是求购单，暂不支持直接下单。若你手上有对应物品，请先联系发布者沟通型号、成色、数量和交付方式。</p>
            )}

            <div className="action-row detail-primary-actions">
              {!isAuthenticated && (
                <Link className="primary-btn" to={`/auth?redirect=/products/${productId}`}>
                  {isWanted ? '登录后联系' : '登录后购买'}
                </Link>
              )}

              {canPurchase && (
                <button className="primary-btn" disabled={actionLoading === 'buy'} onClick={handleBuy} type="button">
                  {actionLoading === 'buy' ? '下单中...' : '立即购买'}
                </button>
              )}

              {canContactPublisher && (
                <button className={isWanted ? 'primary-btn' : 'ghost-btn'} onClick={scrollToChat} type="button">
                  {contactButtonText}
                </button>
              )}
            </div>

            {(isOwner || isAdmin || canContactPublisher) && (
              <div className="detail-secondary-actions">
                <small>更多操作</small>
                <div className="action-row">
                  {isOwner && (
                    <>
                      <Link className="ghost-btn" to={`/publish?productId=${productId}`}>
                        编辑发布
                      </Link>
                      <button className="ghost-btn" onClick={() => setDeleteModalOpen(true)} type="button">
                        下架发布
                      </button>
                      <Link className="ghost-btn" to="/messages">
                        {isWanted ? '求购咨询' : '买家咨询'}
                      </Link>
                    </>
                  )}

                  {isAdmin && !isOwner && (
                    <Link className="ghost-btn" to="/admin">
                      前往后台处理
                    </Link>
                  )}

                  {canContactPublisher && (
                    <button className="ghost-btn" onClick={() => setReportModalOpen(true)} type="button">
                      举报内容
                    </button>
                  )}
                </div>
              </div>
            )}
          </div>

        </div>
      </section>

      <section className="detail-support-grid">
        <div className="detail-support-main">
          <section className="panel detail-support-panel detail-description detail-description-panel">
          <div className="section-header section-header-wrap">
            <div>
              <p className="eyebrow">{isWanted ? '求购细节' : '商品细节'}</p>
              <h3>{isWanted ? '先确认你能否满足这条求购' : '下单前先看清商品描述'}</h3>
              <p className="panel-copy">
                {isWanted
                  ? '重点看型号、期望成色、数量和交付方式，避免沟通半天才发现需求不匹配。'
                  : '先确认品类、成色、数量和交易方式，再结合信誉与聊天记录做决定。'}
              </p>
            </div>
          </div>
          <p>{product.description || (isWanted ? '暂无求购描述' : '暂无商品描述')}</p>
        </section>

        <section className="panel detail-support-panel detail-meta-panel">
          <div className="section-header section-header-wrap">
            <div>
              <p className="eyebrow">发布信息</p>
              <h3>{isWanted ? '发布者与求购要点' : '卖家与交易要点'}</h3>
              <p className="panel-copy">把用户最常回头确认的交易信息集中放在这里，减少来回翻看。</p>
            </div>
          </div>
          <div className="detail-meta-grid">
            <div>
              <span>发布类型</span>
              <strong>{listingTypeLabel(product.listingType)}</strong>
            </div>
            <div>
              <span>{publisherLabel}</span>
              <strong>{product.seller.username}</strong>
            </div>
            <div>
              <span>历史评分</span>
              <strong>{formatRatingValue(product.seller.rating)}</strong>
              <small>{formatRatingCount(product.seller.ratingCount)}</small>
            </div>
            <div>
              <span>发布时间</span>
              <strong>{formatDate(product.createTime)}</strong>
            </div>
            <div>
              <span>数量模式</span>
              <strong>{quantityModeText}</strong>
            </div>
            {!isWanted && (
              <div>
                <span>库存状态</span>
                <strong>剩余 {product.availableQuantity} 件</strong>
                <small>已售 {product.soldQuantity} / 锁定 {product.reservedQuantity}</small>
              </div>
            )}
            {isWanted && (
              <div>
                <span>求购数量</span>
                <strong>{product.totalQuantity} 件</strong>
                <small>当前等待合适供货方联系</small>
              </div>
            )}
            <div>
              <span>{auditCommentLabel}</span>
              <strong>{product.auditComment || '暂无'}</strong>
            </div>
          </div>
        </section>
        </div>

        <ReputationPanel
          className="detail-reputation-panel detail-support-panel"
          description={reputationDescription}
          eyebrow={reputationEyebrow}
          perspective="viewer"
          rating={product.seller.rating}
          ratingCount={product.seller.ratingCount}
          reputation={product.seller.reputation}
          title={reputationTitle}
        />
      </section>

      {shouldShowChatPanel && (
        <section className="panel chat-product-panel" ref={chatPanelRef}>
        <div className="section-header">
          <div>
            <p className="eyebrow">{consultationEyebrow}</p>
            <h2>
              {isOwner ? (isWanted ? '供货方咨询入口' : '买家咨询入口') : isWanted ? '联系求购方聊细节' : '联系卖家聊细节'}
            </h2>
            <p className="panel-copy">
              先把当前发布信息发过去，再围绕价格、数量、成色、见面地点和交付方式继续沟通。
            </p>
          </div>
          {isAuthenticated && (isOwner || canContactPublisher) && <Link className="ghost-btn" to="/messages">打开消息中心</Link>}
        </div>

        {!isAuthenticated && <div className="empty-note">登录后可将当前发布内容直接发给对方，并持续聊天沟通。</div>}
        {isAuthenticated && isOwner && (
          <div className="empty-note">
            你是当前发布者。{isWanted ? '有意向提供物品的用户' : '有意向购买的用户'}会进入消息中心与你沟通。
          </div>
        )}
        {isAuthenticated && !isOwner && isAdmin && <div className="empty-note">管理员账号不参与前台买卖和聊天流程。</div>}
        {isAuthenticated && !isOwner && !isAdmin && product.seller.role !== 'USER' && <div className="empty-note">当前发布不是普通用户发布，暂不支持聊天。</div>}
        {canContactPublisher && chatLoading && !chatDetail && <div className="empty-note">正在加载聊天记录...</div>}

        {canContactPublisher && !chatLoading && !chatDetail && (
          <div className="chat-intro-card">
            <div className="chat-share-card chat-share-preview static">
              <div className="chat-share-card-head">
                <small>{listingTypeLabel(product.listingType)}卡片</small>
                <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
              </div>
              <strong>{product.productName}</strong>
              <small>
                {product.category.categoryName} · {publisherLabel} {product.seller.username}
              </small>
              <strong>{formatPrice(product.price)}</strong>
            </div>

            <label>
              附带一句开场白（可选）
              <textarea
                name="contactDraft"
                onChange={(event) => setContactDraft(event.target.value)}
                placeholder={isWanted ? '例如：我这边有你想收的型号，可以聊下成色和价格吗？' : '例如：你好，这个还在吗？方便聊下交易细节吗？'}
                rows="4"
                value={contactDraft}
              />
            </label>

            <div className="action-row">
              <button className="primary-btn" disabled={actionLoading === 'chat-start'} onClick={handleStartChat} type="button">
                {actionLoading === 'chat-start' ? '发送中...' : '发送当前发布并开始聊天'}
              </button>
            </div>
          </div>
        )}

        {canContactPublisher && chatDetail && (
          <ChatThread
            key={chatDetail.conversation.conversationId}
            detail={chatDetail}
            draft={chatDraft}
            onDraftChange={setChatDraft}
            onSubmit={handleSendChatMessage}
            sending={actionLoading === 'chat-message'}
            negotiationEnabled
            onCreateOffer={handleCreateOffer}
            onAcceptOffer={handleAcceptOffer}
            onRejectOffer={handleRejectOffer}
            offerActionKey={offerActionKey}
            placeholder={isWanted ? '继续确认你能提供的物品、成色、数量、价格和交付方式' : '继续确认价格、时间、地点、验货方式等'}
            submitLabel="继续发送"
          />
        )}
        </section>
      )}

      <section className="review-layout">
        <div className="panel">
          <div className="section-header">
            <div>
              <p className="eyebrow">审核历史</p>
              <h2>状态流转</h2>
            </div>
          </div>

          {auditLogs.length > 0 ? (
            <div className="timeline-list">
              {auditLogs.map((log) => (
                <article className="timeline-item" key={log.logId}>
                  <div className="timeline-head">
                    <strong>{productAuditActionLabel(log.actionType)}</strong>
                    <small>{formatDate(log.createTime)}</small>
                  </div>
                  <p>
                    {log.previousStatus || '初始状态'} → {log.newStatus || '未变更'}
                  </p>
                  <small>
                    {log.operatorName || '系统'} · {log.commentText || '无补充说明'}
                  </small>
                </article>
              ))}
            </div>
          ) : (
            <div className="empty-note">暂无审核历史记录</div>
          )}
        </div>

        {!isWanted && (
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
                    <div className="summary-strip compact-summary-strip review-dimension-strip">
                      <span>描述一致 {formatRatingValue(review.descriptionMatchScore)}</span>
                      <span>沟通效率 {formatRatingValue(review.communicationScore)}</span>
                      <span>履约准时 {formatRatingValue(review.punctualityScore)}</span>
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
        )}

        {isWanted && <div className="panel empty-note">求购单暂不支持订单评价，建议通过聊天先沟通交易细节。</div>}

        {!isWanted && isAuthenticated && !isOwner && !isAdmin && user?.role === 'USER' && canReviewProduct && !hasReviewed && (
          <form className="panel compact-form" onSubmit={handleReview}>
            <div className="section-header">
              <div>
                <p className="eyebrow">评价入口</p>
                <h2>提交评价</h2>
              </div>
            </div>

            {reviewScoreFields.map(([field, label]) => (
              <label key={field}>
                {label}
                <select
                  name={field}
                  onChange={(event) => setReviewForm((current) => ({ ...current, [field]: event.target.value }))}
                  value={reviewForm[field]}
                >
                  {[5, 4, 3, 2, 1].map((item) => (
                    <option key={item} value={item}>
                      {item} 星
                    </option>
                  ))}
                </select>
              </label>
            ))}

            <label>
              评价内容
              <textarea
                name="comment"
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

        {!isWanted && isAuthenticated && !isOwner && !isAdmin && user?.role === 'USER' && hasReviewed && <div className="panel empty-note">你已经评价过该商品，无需重复提交。</div>}
        {!isWanted && isAuthenticated && !isOwner && !isAdmin && user?.role === 'USER' && !canReviewProduct && !hasReviewed && <div className="panel empty-note">请在完成该商品相关订单后再提交评价。</div>}
      </section>

      <ActionModal
        cancelLabel="再想想"
        confirmLabel="确认下架"
        description="下架后该内容将从公开列表中隐藏，但历史审核和聊天数据仍会保留。"
        loading={actionLoading === 'delete'}
        onClose={() => setDeleteModalOpen(false)}
        onConfirm={handleDelete}
        open={deleteModalOpen}
        title="确认下架当前发布"
        tone="danger"
      />

      <ActionModal
        confirmLabel="提交举报"
        description="请描述具体问题，管理员会根据举报内容进行审核处理。"
        loading={actionLoading === 'report'}
        noteLabel="举报原因"
        notePlaceholder="例如：虚假描述、违规信息、恶意骚扰等"
        noteValue={reportReason}
        onClose={() => {
          setReportModalOpen(false)
          setReportReason('')
        }}
        onConfirm={handleReport}
        onNoteChange={setReportReason}
        open={reportModalOpen}
        title="举报当前内容"
        tone="danger"
      />
    </section>
  )
}

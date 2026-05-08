import { useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import ActionModal from './ActionModal'
import { formatDate, formatPrice, formatRatingText, isWantedListingType, listingTypeLabel, statusClass } from '../lib/format'

function roleLabel(role) {
  return role === 'SELLER' ? '卖家' : '买家'
}

function offerStatusLabel(status) {
  if (status === 'ACCEPTED') {
    return '已确认'
  }
  if (status === 'REJECTED') {
    return '已拒绝'
  }
  if (status === 'SUPERSEDED') {
    return '已替代'
  }
  return '待确认'
}

function createInitialOfferForm(product) {
  if (!product) {
    return { productId: '', price: '', quantity: '1', note: '' }
  }
  const price = typeof product.price === 'number' && Number.isFinite(product.price) ? product.price.toFixed(2) : ''
  return {
    productId: String(product.productId),
    price,
    quantity: '1',
    note: '',
  }
}

function findNegotiableProduct(products, productId) {
  return products.find((product) => String(product.productId) === String(productId))
}

function resolveOfferDraft(form, products, fallbackProduct, lockedProductId) {
  const requestedProduct = findNegotiableProduct(products, lockedProductId ?? form.productId)
  const selectedProduct = requestedProduct ?? fallbackProduct ?? null
  const selectedProductId = selectedProduct ? String(selectedProduct.productId) : ''
  const fallbackForm = createInitialOfferForm(fallbackProduct)
  const selectionMissing =
    !lockedProductId &&
    Boolean(form.productId) &&
    !findNegotiableProduct(products, form.productId)

  return {
    product: selectedProduct,
    productId: lockedProductId ?? selectedProductId,
    price: selectionMissing ? fallbackForm.price : form.price,
    quantity: selectedProduct?.singleItem ? '1' : selectionMissing ? fallbackForm.quantity : form.quantity,
    note: form.note,
  }
}

function inventorySummaryLabel(product, isWanted) {
  if (!product) {
    return '暂无可议价商品'
  }
  if (product.singleItem) {
    return isWanted ? '单件求购' : '单件商品'
  }
  return isWanted ? `当前求购 ${product.availableQuantity} 件` : `剩余可售 ${product.availableQuantity} 件`
}

function orderPath(role, orderId) {
  if (!orderId) {
    return '/orders'
  }
  return role === 'BUYER' ? `/orders?orderId=${orderId}` : `/orders?tab=sales&orderId=${orderId}`
}

function renderOfferHint(message, currentRole) {
  if (!message.negotiation) {
    return null
  }
  if (message.negotiation.status === 'ACCEPTED') {
    return currentRole === 'BUYER' ? '议价已确认，请按订单流程尽快完成支付。' : '议价已确认，等待买家完成支付。'
  }
  if (message.negotiation.status === 'REJECTED') {
    return '该报价已被拒绝，可以继续发起新的报价或还价。'
  }
  if (message.negotiation.status === 'SUPERSEDED') {
    return '该报价已经被新的报价或还价替代。'
  }
  return message.self ? '等待对方确认、还价或拒绝。' : '你可以接受、继续还价，或直接拒绝这张报价卡。'
}

export default function ChatThread({
  detail,
  draft,
  onDraftChange,
  onSubmit,
  sending,
  placeholder = '输入你想继续确认的内容',
  submitLabel = '发送消息',
  negotiationEnabled = false,
  onCreateOffer,
  onAcceptOffer,
  onRejectOffer,
  offerActionKey = '',
}) {
  const [offerForm, setOfferForm] = useState(() => createInitialOfferForm(detail?.conversation?.product))
  const [replyingToMessageId, setReplyingToMessageId] = useState(null)
  const [pendingOfferAction, setPendingOfferAction] = useState(null)
  const bottomRef = useRef(null)

  const conversation = detail?.conversation ?? null
  const messages = detail?.messages ?? []
  const isWanted = conversation ? isWantedListingType(conversation.product.listingType) : false
  const negotiableProducts =
    Array.isArray(detail?.negotiableProducts) && detail.negotiableProducts.length > 0
      ? detail.negotiableProducts
      : conversation
        ? [conversation.product]
        : []

  const defaultOfferProduct =
    negotiableProducts.find((product) => product.productId === conversation?.product?.productId) ??
    negotiableProducts[0] ??
    conversation?.product ??
    null

  const replyingMessage = replyingToMessageId ? messages.find((message) => message.messageId === replyingToMessageId) : null
  const activeReplyingMessage = replyingMessage?.negotiation?.status === 'PENDING' ? replyingMessage : null
  const activeReplyingToMessageId = activeReplyingMessage?.messageId ?? null
  const lockedOfferProductId = activeReplyingMessage?.negotiation?.productId ? String(activeReplyingMessage.negotiation.productId) : null
  const resolvedOfferDraft = resolveOfferDraft(offerForm, negotiableProducts, defaultOfferProduct, lockedOfferProductId)
  const selectedOfferProduct = resolvedOfferDraft.product
  const lastMessageId = messages.at(-1)?.messageId ?? null

  const inventorySummary = inventorySummaryLabel(selectedOfferProduct, isWanted)
  const negotiationAvailable =
    negotiationEnabled &&
    !isWanted &&
    Boolean(selectedOfferProduct) &&
    selectedOfferProduct.status === '在售' &&
    Number.isFinite(selectedOfferProduct.availableQuantity) &&
    selectedOfferProduct.availableQuantity > 0

  const offerActionBusy = Boolean(offerActionKey)

  useEffect(() => {
    bottomRef.current?.scrollIntoView({ behavior: 'smooth', block: 'end' })
  }, [messages.length, lastMessageId])

  if (!detail || !conversation) {
    return null
  }

  const handleReply = (message) => {
    if (!message?.negotiation) {
      return
    }
    setReplyingToMessageId(message.messageId)
    setOfferForm({
      productId: String(message.negotiation.productId ?? conversation.product.productId),
      price: Number(message.negotiation.price).toFixed(2),
      quantity: String(message.negotiation.quantity ?? 1),
      note: '',
    })
  }

  const handleOfferProductChange = (event) => {
    const nextProduct = negotiableProducts.find((product) => String(product.productId) === event.target.value)
    setOfferForm((current) => ({
      ...current,
      productId: event.target.value,
      price: typeof nextProduct?.price === 'number' && Number.isFinite(nextProduct.price) ? nextProduct.price.toFixed(2) : current.price,
      quantity: '1',
    }))
  }

  const handleOfferSubmit = async (event) => {
    event.preventDefault()
    if (!onCreateOffer) {
      return
    }
    if (typeof event.currentTarget.reportValidity === 'function' && !event.currentTarget.reportValidity()) {
      return
    }

    const price = Number(resolvedOfferDraft.price)
    const quantity = selectedOfferProduct?.singleItem ? 1 : Number(resolvedOfferDraft.quantity)
    if (!Number.isFinite(price) || price <= 0 || !Number.isInteger(quantity) || quantity < 1 || !selectedOfferProduct) {
      return
    }
    if (!selectedOfferProduct.singleItem && quantity > selectedOfferProduct.availableQuantity) {
      return
    }

    await onCreateOffer({
      productId: selectedOfferProduct.productId,
      price,
      quantity,
      note: resolvedOfferDraft.note.trim() || undefined,
      parentMessageId: activeReplyingToMessageId || undefined,
    })

    setOfferForm(createInitialOfferForm(defaultOfferProduct))
    setReplyingToMessageId(null)
  }

  const handleConfirmOfferAction = async () => {
    if (!pendingOfferAction) {
      return
    }

    if (pendingOfferAction.type === 'accept') {
      await onAcceptOffer?.(pendingOfferAction.messageId)
    } else {
      await onRejectOffer?.(pendingOfferAction.messageId)
    }
    setPendingOfferAction(null)
  }

  return (
    <div className="chat-thread-shell">
      <div className="chat-thread-header">
        <div>
          <p className="eyebrow">{roleLabel(conversation.peerRole)}会话</p>
          <h2>{conversation.peer.username}</h2>
          <p className="panel-copy">
            围绕 {listingTypeLabel(conversation.product.listingType)} “{conversation.product.productName}” 沟通，最近更新于 {formatDate(conversation.lastMessageTime)}
          </p>
        </div>

        <div className="chat-thread-actions">
          <span className="summary-pill">
            {roleLabel(conversation.peerRole)} · {formatRatingText(conversation.peer.rating, conversation.peer.ratingCount, '历史评分')}
          </span>
          <Link className="ghost-btn" to={`/products/${conversation.product.productId}`}>
            查看详情
          </Link>
        </div>
      </div>

      {negotiationEnabled && (
        <section className="chat-negotiation-panel">
          <div className="chat-negotiation-panel-head">
            <div>
              <p className="eyebrow">议价卡</p>
              <h3>聊天内报价 / 还价 / 确认</h3>
              <p className="panel-copy">
                {conversation.currentRole === 'BUYER'
                  ? '你可以从对方当前在售的商品里选择本次议价对象，再发起报价或还价。'
                  : '你可以切换为自己当前发布的其他在售商品，再继续报价或还价。'}
              </p>
            </div>
            <span className="summary-pill">{inventorySummary}</span>
          </div>

          {negotiationAvailable ? (
            <form className="chat-offer-form" onSubmit={handleOfferSubmit}>
              {activeReplyingMessage?.negotiation && (
                <div className="chat-offer-replying">
                  <strong>当前正在还价</strong>
                  <small>
                    {activeReplyingMessage.negotiation.productName} · 对方报价 {formatPrice(activeReplyingMessage.negotiation.price)} · 数量{' '}
                    {activeReplyingMessage.negotiation.quantity}
                  </small>
                  <button className="text-link" onClick={() => setReplyingToMessageId(null)} type="button">
                    取消还价
                  </button>
                </div>
              )}

              {selectedOfferProduct && (
                <div className="chat-offer-product-row">
                  {negotiableProducts.length > 1 ? (
                    <label>
                      议价商品
                      <select
                        disabled={offerActionBusy || Boolean(activeReplyingToMessageId)}
                        name="offerProductId"
                        onChange={handleOfferProductChange}
                        value={resolvedOfferDraft.productId}
                      >
                        {negotiableProducts.map((product) => (
                          <option key={product.productId} value={String(product.productId)}>
                            {product.productName} · {formatPrice(product.price)} · {product.singleItem ? '单件商品' : `剩余 ${product.availableQuantity} 件`}
                          </option>
                        ))}
                      </select>
                    </label>
                  ) : (
                    <div className="chat-offer-product-summary">
                      <span>议价商品</span>
                      <strong>{selectedOfferProduct.productName}</strong>
                      <small>
                        {formatPrice(selectedOfferProduct.price)} · {inventorySummaryLabel(selectedOfferProduct, isWanted)}
                      </small>
                    </div>
                  )}
                </div>
              )}

              <div className="chat-offer-grid">
                <label>
                  议价单价
                  <input
                    inputMode="decimal"
                    min="0.01"
                    name="offerPrice"
                    onChange={(event) => setOfferForm((current) => ({ ...current, price: event.target.value }))}
                    placeholder="例如 18.80"
                    required
                    step="0.01"
                    type="number"
                    value={resolvedOfferDraft.price}
                  />
                </label>

                {!selectedOfferProduct?.singleItem && (
                  <label>
                    数量
                    <input
                      inputMode="numeric"
                      max={Math.max(selectedOfferProduct?.availableQuantity ?? 1, 1)}
                      min="1"
                      name="offerQuantity"
                      onChange={(event) => setOfferForm((current) => ({ ...current, quantity: event.target.value }))}
                      required
                      step="1"
                      type="number"
                      value={resolvedOfferDraft.quantity}
                    />
                  </label>
                )}
              </div>

              <label>
                议价备注
                <textarea
                  maxLength="200"
                  name="offerNote"
                  onChange={(event) => setOfferForm((current) => ({ ...current, note: event.target.value }))}
                  placeholder="例如：今晚图书馆门口面交，价格可以按这个确认"
                  rows="3"
                  value={resolvedOfferDraft.note}
                />
              </label>

              <div className="chat-offer-form-footer">
                <small>接受报价后会自动生成待支付订单，并保留本次议价记录。</small>
                <button className="primary-btn" disabled={offerActionBusy} type="submit">
                  {offerActionKey.startsWith('create:') ? '发送中...' : activeReplyingToMessageId ? '发送还价卡' : '发送报价卡'}
                </button>
              </div>
            </form>
          ) : (
            <div className="empty-note">
              {isWanted ? '求购单暂不支持自动生成订单的议价卡。' : '当前商品状态或库存不允许继续发起新的议价卡。'}
            </div>
          )}
        </section>
      )}

      <div className="chat-message-list">
        {messages.length > 0 ? (
          messages.map((message) => {
            const pendingNegotiation = message.negotiation?.status === 'PENDING'
            const messageNegotiationProduct = message.negotiation
              ? negotiableProducts.find((product) => product.productId === message.negotiation.productId) ??
                (conversation.product.productId === message.negotiation.productId ? conversation.product : null)
              : null
            const canRespond = Boolean(message.negotiation) && pendingNegotiation && !message.self
            const canAcceptOrReply =
              canRespond &&
              !isWanted &&
              Boolean(messageNegotiationProduct) &&
              messageNegotiationProduct.status === '在售' &&
              Number.isFinite(messageNegotiationProduct.availableQuantity) &&
              messageNegotiationProduct.availableQuantity > 0

            return (
              <article className={`chat-message ${message.self ? 'self' : ''}`} key={message.messageId}>
                <div className="chat-message-meta">
                  <strong>{message.self ? '我' : message.senderName}</strong>
                  <small>{formatDate(message.createTime)}</small>
                </div>

                {message.productShare && (
                  <Link className="chat-share-card" to={`/products/${message.productShare.productId}`}>
                    <div className="chat-share-card-head">
                      <small>{isWanted ? '求购卡片' : '商品卡片'}</small>
                      <span className={`status-pill ${statusClass(message.productShare.status)}`}>{message.productShare.status}</span>
                    </div>
                    <strong>{message.productShare.productName}</strong>
                    <small>{message.productShare.categoryName}</small>
                    <strong>{formatPrice(message.productShare.price)}</strong>
                  </Link>
                )}

                {message.negotiation && (
                  <div className="chat-negotiation-card">
                    <div className="chat-share-card-head">
                      <small>{message.negotiation.status === 'ACCEPTED' ? '确认卡' : message.negotiation.parentMessageId ? '还价卡' : '报价卡'}</small>
                      <span className={`status-pill ${statusClass(message.negotiation.status)}`}>{offerStatusLabel(message.negotiation.status)}</span>
                    </div>

                    {message.negotiation.productId && (
                      <Link className="chat-offer-product-link" to={`/products/${message.negotiation.productId}`}>
                        议价商品：{message.negotiation.productName}
                      </Link>
                    )}

                    <div className="chat-negotiation-values">
                      <strong>{formatPrice(message.negotiation.price)}</strong>
                      <span>数量 {message.negotiation.quantity}</span>
                    </div>

                    <small>{renderOfferHint(message, conversation.currentRole)}</small>
                    {canRespond && !canAcceptOrReply && <small>该商品当前已不满足继续议价条件，你仍然可以先拒绝这张报价卡。</small>}
                    {message.messageText && <p>{message.messageText}</p>}

                    {message.negotiation.orderId && (
                      <Link className="ghost-btn chat-order-link" to={orderPath(conversation.currentRole, message.negotiation.orderId)}>
                        查看订单 #{message.negotiation.orderId}
                      </Link>
                    )}

                    {canRespond && (
                      <div className="chat-negotiation-actions">
                        {canAcceptOrReply && (
                          <button
                            className="primary-btn"
                            disabled={offerActionBusy}
                            onClick={() =>
                              setPendingOfferAction({
                                type: 'accept',
                                messageId: message.messageId,
                                title: '确认接受当前议价',
                                description: '接受后会自动生成订单，并把当前报价写入订单记录。',
                                confirmLabel: '确认接受',
                              })
                            }
                            type="button"
                          >
                            {offerActionKey === `accept:${message.messageId}` ? '处理中...' : '接受议价'}
                          </button>
                        )}
                        {canAcceptOrReply && (
                          <button className="ghost-btn" disabled={offerActionBusy} onClick={() => handleReply(message)} type="button">
                            {activeReplyingToMessageId === message.messageId ? '正在还价' : '继续还价'}
                          </button>
                        )}
                        <button
                          className="ghost-btn"
                          disabled={offerActionBusy}
                          onClick={() =>
                            setPendingOfferAction({
                              type: 'reject',
                              messageId: message.messageId,
                              title: '确认拒绝当前议价',
                              description: '拒绝后当前报价会结束，但你们仍然可以继续发送新的报价卡。',
                              confirmLabel: '确认拒绝',
                            })
                          }
                          type="button"
                        >
                          {offerActionKey === `reject:${message.messageId}` ? '处理中...' : '拒绝'}
                        </button>
                      </div>
                    )}
                  </div>
                )}

                {!message.negotiation && message.messageText && <p>{message.messageText}</p>}
                {message.self && <small className="chat-read-indicator">{message.readByCounterparty ? '对方已读' : '等待对方查看'}</small>}
              </article>
            )
          })
        ) : (
          <div className="empty-note">暂无聊天消息</div>
        )}
        <div ref={bottomRef} />
      </div>

      <form className="chat-composer" onSubmit={onSubmit}>
        <textarea
          name="messageDraft"
          onChange={(event) => onDraftChange(event.target.value)}
          placeholder={placeholder}
          rows="4"
          value={draft}
        />

        <div className="chat-composer-footer">
          <small>聊天消息、商品快照、议价卡和已读状态都会保存。</small>
          <button className="primary-btn" disabled={sending} type="submit">
            {sending ? '发送中...' : submitLabel}
          </button>
        </div>
      </form>

      <ActionModal
        cancelLabel="再想想"
        confirmLabel={pendingOfferAction?.confirmLabel || '确认'}
        description={pendingOfferAction?.description}
        loading={
          Boolean(pendingOfferAction) &&
          (offerActionKey === `accept:${pendingOfferAction.messageId}` || offerActionKey === `reject:${pendingOfferAction.messageId}`)
        }
        onClose={() => setPendingOfferAction(null)}
        onConfirm={handleConfirmOfferAction}
        open={Boolean(pendingOfferAction)}
        title={pendingOfferAction?.title || '确认处理当前议价'}
      />
    </div>
  )
}

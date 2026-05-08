import { useEffect, useEffectEvent, useState } from 'react'
import { request } from '../api/client'
import ChatThread from '../components/ChatThread'
import FeedbackNotice from '../components/FeedbackNotice'
import { isArchivedChatConversation, splitArchivedRecords } from '../lib/demoRecords'
import { formatDate, formatPrice, formatRatingText, statusClass } from '../lib/format'

const CHAT_DRAFT_STORAGE_KEY = 'campus-trade-chat-drafts'

function roleLabel(role) {
  return role === 'SELLER' ? '卖家' : '买家'
}

function sortConversations(list) {
  return [...list].sort((left, right) => {
    const unreadDelta = (right.unreadCount ?? 0) - (left.unreadCount ?? 0)
    if (unreadDelta !== 0) {
      return unreadDelta
    }

    return new Date(right.lastMessageTime).getTime() - new Date(left.lastMessageTime).getTime()
  })
}

export default function MessagesPage() {
  const [conversations, setConversations] = useState([])
  const [selectedConversationId, setSelectedConversationId] = useState(null)
  const [selectedDetail, setSelectedDetail] = useState(null)
  const [draft, setDraft] = useState('')
  const [conversationKeyword, setConversationKeyword] = useState('')
  const [showArchivedRecords, setShowArchivedRecords] = useState(false)
  const [isCompactLayout, setIsCompactLayout] = useState(() =>
    typeof window !== 'undefined' ? window.matchMedia('(max-width: 900px)').matches : false,
  )
  const [loadingList, setLoadingList] = useState(true)
  const [loadingDetail, setLoadingDetail] = useState(false)
  const [sending, setSending] = useState(false)
  const [offerActionKey, setOfferActionKey] = useState('')
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [isPageVisible, setIsPageVisible] = useState(() =>
    typeof document === 'undefined' ? true : document.visibilityState === 'visible',
  )

  const mergeConversationSummary = (summary) => {
    if (!summary) {
      return
    }
    setConversations((current) =>
      sortConversations(
        current.some((item) => item.conversationId === summary.conversationId)
          ? current.map((item) => (item.conversationId === summary.conversationId ? summary : item))
          : [summary, ...current]
      )
    )
  }

  const applyConversationDetail = (detail) => {
    setSelectedDetail(detail)
    mergeConversationSummary(detail?.conversation)
  }

  const fetchConversations = async ({ silent = false } = {}) => {
    if (!silent) {
      setLoadingList(true)
    }
    try {
      const data = sortConversations(await request('/chat/conversations'))
      setConversations(data)
      setSelectedConversationId((current) => {
        if (data.length === 0) {
          return null
        }
        if (current && data.some((item) => item.conversationId === current)) {
          return current
        }
        return isCompactLayout ? null : data[0].conversationId
      })
      if (!silent) {
        setFeedback((current) => (current.type === 'danger' ? current : { type: '', text: '' }))
      }
    } catch (error) {
      if (!silent) {
        setFeedback({ type: 'danger', text: error.message })
        setConversations([])
        setSelectedConversationId(null)
        setSelectedDetail(null)
      }
    } finally {
      if (!silent) {
        setLoadingList(false)
      }
    }
  }

  const loadConversations = useEffectEvent(fetchConversations)

  const { visible: activeConversations, archived: archivedConversations } = splitArchivedRecords(
    conversations,
    isArchivedChatConversation,
  )
  const archivedConversationCount = archivedConversations.length
  const conversationPool = showArchivedRecords ? conversations : activeConversations
  const visibleConversations = conversationPool.filter((conversation) => {
    if (!conversationKeyword.trim()) {
      return true
    }

    const keyword = conversationKeyword.trim().toLowerCase()
    return [
      conversation.peer.username,
      conversation.product.productName,
      conversation.lastMessagePreview,
    ].some((value) => value?.toLowerCase().includes(keyword))
  })
  const visibleConversationIds = visibleConversations.map((conversation) => conversation.conversationId).join(',')
  const firstVisibleConversationId = visibleConversations[0]?.conversationId ?? null
  const selectedConversationVisible =
    selectedConversationId != null && visibleConversations.some((conversation) => conversation.conversationId === selectedConversationId)
  const unreadConversationCount = conversationPool.filter((conversation) => (conversation.unreadCount ?? 0) > 0).length
  const unreadMessageCount = conversationPool.reduce((total, conversation) => total + (conversation.unreadCount ?? 0), 0)

  const fetchConversationDetail = async (conversationId, { silent = false } = {}) => {
    if (!conversationId) {
      setSelectedDetail(null)
      return
    }
    if (!silent) {
      setLoadingDetail(true)
    }
    try {
      const data = await request(`/chat/conversations/${conversationId}`)
      applyConversationDetail(data)
      if (!silent) {
        setFeedback((current) => (current.type === 'danger' ? current : { type: '', text: '' }))
      }
    } catch (error) {
      if (!silent) {
        setFeedback({ type: 'danger', text: error.message })
        setSelectedDetail(null)
      }
    } finally {
      if (!silent) {
        setLoadingDetail(false)
      }
    }
  }

  const loadConversationDetail = useEffectEvent(fetchConversationDetail)

  useEffect(() => {
    loadConversations()
  }, [])

  useEffect(() => {
    const mediaQuery = window.matchMedia('(max-width: 900px)')
    const handleChange = (event) => setIsCompactLayout(event.matches)

    setIsCompactLayout(mediaQuery.matches)

    if (typeof mediaQuery.addEventListener === 'function') {
      mediaQuery.addEventListener('change', handleChange)
      return () => mediaQuery.removeEventListener('change', handleChange)
    }

    mediaQuery.addListener(handleChange)
    return () => mediaQuery.removeListener(handleChange)
  }, [])

  useEffect(() => {
    const handleVisibilityChange = () => {
      setIsPageVisible(document.visibilityState === 'visible')
    }

    document.addEventListener('visibilitychange', handleVisibilityChange)
    return () => document.removeEventListener('visibilitychange', handleVisibilityChange)
  }, [])

  useEffect(() => {
    if (!selectedConversationId) {
      setSelectedDetail(null)
      return
    }
    loadConversationDetail(selectedConversationId)
  }, [selectedConversationId])

  useEffect(() => {
    if (!isPageVisible) {
      return undefined
    }

    const timer = window.setInterval(() => {
      loadConversations({ silent: true })
      if (selectedConversationId) {
        loadConversationDetail(selectedConversationId, { silent: true })
      }
    }, 8000)

    return () => window.clearInterval(timer)
  }, [isPageVisible, selectedConversationId])

  useEffect(() => {
    if (!selectedConversationId) {
      setDraft('')
      return
    }

    try {
      const raw = window.localStorage.getItem(CHAT_DRAFT_STORAGE_KEY)
      const draftMap = raw ? JSON.parse(raw) : {}
      setDraft(draftMap[String(selectedConversationId)] ?? '')
    } catch {
      setDraft('')
    }
  }, [selectedConversationId])

  useEffect(() => {
    if (!selectedConversationId) {
      return
    }

    try {
      const raw = window.localStorage.getItem(CHAT_DRAFT_STORAGE_KEY)
      const draftMap = raw ? JSON.parse(raw) : {}
      if (draft.trim()) {
        draftMap[String(selectedConversationId)] = draft
      } else {
        delete draftMap[String(selectedConversationId)]
      }
      window.localStorage.setItem(CHAT_DRAFT_STORAGE_KEY, JSON.stringify(draftMap))
    } catch {
      // Ignore local persistence failures and keep in-memory drafts available.
    }
  }, [selectedConversationId, draft])

  useEffect(() => {
    if (!isCompactLayout && !selectedConversationId && conversationPool.length > 0) {
      setSelectedConversationId(conversationPool[0].conversationId)
    }
  }, [isCompactLayout, selectedConversationId, conversationPool])

  useEffect(() => {
    if (!selectedConversationId) {
      return
    }

    if (selectedConversationVisible) {
      return
    }

    if (isCompactLayout) {
      setSelectedConversationId(null)
      return
    }

    setSelectedConversationId(firstVisibleConversationId)
  }, [selectedConversationId, isCompactLayout, selectedConversationVisible, firstVisibleConversationId, visibleConversationIds])

  const handleSend = async (event) => {
    event.preventDefault()
    if (!selectedConversationId || !draft.trim()) {
      setFeedback({ type: 'danger', text: '请输入要发送的消息内容' })
      return
    }

    setSending(true)
    try {
      const data = await request(`/chat/conversations/${selectedConversationId}/messages`, {
        method: 'POST',
        body: { message: draft.trim() },
      })
      applyConversationDetail(data)
      setDraft('')
      try {
        const raw = window.localStorage.getItem(CHAT_DRAFT_STORAGE_KEY)
        const draftMap = raw ? JSON.parse(raw) : {}
        delete draftMap[String(selectedConversationId)]
        window.localStorage.setItem(CHAT_DRAFT_STORAGE_KEY, JSON.stringify(draftMap))
      } catch {
        // Keep send success independent from local draft cleanup.
      }
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setSending(false)
    }
  }

  const handleCreateOffer = async (payload) => {
    if (!selectedConversationId) {
      throw new Error('当前未选择会话')
    }

    setOfferActionKey(`create:${selectedConversationId}`)
    try {
      const data = await request(`/chat/conversations/${selectedConversationId}/offers`, {
        method: 'POST',
        body: payload,
      })
      applyConversationDetail(data)
      setFeedback({ type: 'success', text: payload.parentMessageId ? '还价卡已发送' : '报价卡已发送' })
      return data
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
      const data = await request(`/chat/messages/${messageId}/offer/accept`, {
        method: 'PUT',
      })
      applyConversationDetail(data)
      setFeedback({ type: 'success', text: '议价已确认，订单已生成' })
      return data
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
      const data = await request(`/chat/messages/${messageId}/offer/reject`, {
        method: 'PUT',
      })
      applyConversationDetail(data)
      setFeedback({ type: 'success', text: '议价已拒绝' })
      return data
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
      throw error
    } finally {
      setOfferActionKey('')
    }
  }

  const showConversationList = !isCompactLayout || !selectedConversationId
  const showConversationDetail = !isCompactLayout || Boolean(selectedConversationId)

  return (
    <section className="page-stack">
      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <section className="panel message-hero">
        <p className="eyebrow">消息中心</p>
        <h1>商品咨询与聊天</h1>
        <p className="panel-copy">买家和卖家可以围绕具体商品持续沟通。商品卡片、消息内容和已读状态都会持久化写入 Oracle 11g。</p>
      </section>

      <section className={`chat-layout ${isCompactLayout ? 'compact' : ''}`}>
        {showConversationList && (
          <section className="panel chat-sidebar">
            <div className="section-header">
              <div>
                <p className="eyebrow">会话列表</p>
                <h2>会话列表</h2>
              </div>
              {isCompactLayout && <span className="summary-pill">{visibleConversations.length} 个会话</span>}
            </div>

            {archivedConversationCount > 0 && (
              <div className="action-row">
                <span className="summary-pill">
                  {showArchivedRecords ? `已展开 ${archivedConversationCount} 条归档联调会话` : `默认已折叠 ${archivedConversationCount} 条归档联调会话`}
                </span>
                <button className="ghost-btn" onClick={() => setShowArchivedRecords((current) => !current)} type="button">
                  {showArchivedRecords ? '隐藏归档记录' : `显示归档记录（${archivedConversationCount}）`}
                </button>
              </div>
            )}

            <div className="filter-toolbar chat-toolbar">
              <label>
                搜索会话
                <input
                  name="conversationKeyword"
                  onChange={(event) => setConversationKeyword(event.target.value)}
                  placeholder="搜索卖家、买家、商品或最近消息"
                  value={conversationKeyword}
                />
              </label>
            </div>

            <div className="summary-strip">
              <span>当前范围 {conversationPool.length}</span>
              <span>未读会话 {unreadConversationCount}</span>
              <span>未读消息 {unreadMessageCount}</span>
            </div>

            {loadingList ? (
              <div className="empty-note">会话列表加载中...</div>
            ) : visibleConversations.length > 0 ? (
              <div className="chat-list">
                {visibleConversations.map((conversation) => (
                  <button
                    className={`chat-list-item ${selectedConversationId === conversation.conversationId ? 'active' : ''}`}
                    key={conversation.conversationId}
                    onClick={() => setSelectedConversationId(conversation.conversationId)}
                    type="button"
                  >
                    <div className="chat-list-item-top">
                      <div>
                        <strong>{conversation.peer.username}</strong>
                        <small>{roleLabel(conversation.peerRole)} · {formatRatingText(conversation.peer.rating, conversation.peer.ratingCount)}</small>
                      </div>
                      {conversation.unreadCount > 0 && <span className="chat-unread-badge">{conversation.unreadCount}</span>}
                    </div>

                    <div className="chat-list-item-meta">
                      <span>{conversation.product.productName}</span>
                      <small>
                        {formatPrice(conversation.product.price)} · {formatDate(conversation.lastMessageTime)}
                      </small>
                    </div>

                    <div className="chat-list-item-preview">
                      <span className={`status-pill ${statusClass(conversation.product.status)}`}>{conversation.product.status}</span>
                      <small>{conversation.lastMessagePreview || '暂无消息'}</small>
                    </div>
                  </button>
                ))}
              </div>
            ) : (
              <div className="empty-note">
                {conversationPool.length > 0
                  ? '当前筛选下没有匹配会话。'
                  : archivedConversationCount > 0 && !showArchivedRecords
                    ? '当前仅剩归档联调会话，点击“显示归档记录”后可继续查看历史样例。'
                    : '暂时还没有商品咨询。你可以先去商品详情页联系卖家。'}
              </div>
            )}
          </section>
        )}

        {showConversationDetail && (
          <section className="panel chat-main">
            {isCompactLayout && selectedConversationId && (
              <div className="message-mobile-back">
                <button className="ghost-btn" onClick={() => setSelectedConversationId(null)} type="button">
                  返回会话列表
                </button>
              </div>
            )}

            {loadingDetail ? (
              <div className="empty-note">正在加载聊天内容...</div>
            ) : selectedDetail ? (
              <ChatThread
                key={selectedDetail.conversation.conversationId}
                detail={selectedDetail}
                draft={draft}
                onDraftChange={setDraft}
                onSubmit={handleSend}
                sending={sending}
                negotiationEnabled
                onCreateOffer={handleCreateOffer}
                onAcceptOffer={handleAcceptOffer}
                onRejectOffer={handleRejectOffer}
                offerActionKey={offerActionKey}
                placeholder="输入你想继续确认的细节，例如交易时间、地点、成色等"
                submitLabel="发送回复"
              />
            ) : (
              <div className="empty-note">请选择左侧会话，或先在商品详情页发起联系。</div>
            )}
          </section>
        )}
      </section>
    </section>
  )
}

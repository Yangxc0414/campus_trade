import { useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { getApiBaseUrl, request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { isArchivedSupportConversation, splitArchivedRecords } from '../lib/demoRecords'
import { formatDate } from '../lib/format'

const AI_SUPPORT_USERNAME = 'ai_support_bot'

const streamStatusLabels = {
  idle: '未连接',
  connecting: '连接中',
  live: '实时同步中',
  retrying: '正在重连',
}

const adminShortcuts = [
  {
    to: '/orders',
    title: '订单中心',
    description: '联动核对支付、完成和取消订单的上下文。',
  },
  {
    to: '/admin',
    title: '管理后台',
    description: '继续处理审核建议、举报和运营维护任务。',
  },
  {
    to: '/profile',
    title: '个人信息',
    description: '查看管理员账号安全设置与最近登录记录。',
  },
]

const supportModeOptions = [
  {
    value: true,
    label: 'AI客服优先',
    tag: '快速答疑',
    description: '适合咨询流程、入口、审核进度、常见规则等问题，系统会先给出建议，管理员仍可继续跟进。',
    caption: '优先拿到即时回复，同时保留人工继续接手的空间。',
  },
  {
    value: false,
    label: '仅人工客服',
    tag: '人工处理',
    description: '适合申诉、订单纠纷、举报处理、误审说明等需要人工判断的问题，系统不会自动发送 AI 回复。',
    caption: '后续消息只等待管理员人工接待，更适合需要明确责任判断的场景。',
  },
]

function formatUnreadBadge(count) {
  if (count > 99) {
    return '99+'
  }
  return String(count)
}

function normalizeAiAssistantEnabled(value) {
  return value !== false
}

function isAiSupportSender(name, role) {
  return role === 'ADMIN' && name === AI_SUPPORT_USERNAME
}

function displaySenderName(name, role) {
  return isAiSupportSender(name, role) ? 'AI客服' : name
}

function supportModeLabel(aiAssistantEnabled) {
  return normalizeAiAssistantEnabled(aiAssistantEnabled) ? 'AI客服优先' : '仅人工客服'
}

function supportModeVariant(aiAssistantEnabled) {
  return normalizeAiAssistantEnabled(aiAssistantEnabled) ? 'ai' : 'human'
}

function supportModeDescription(aiAssistantEnabled) {
  return normalizeAiAssistantEnabled(aiAssistantEnabled)
    ? 'AI 客服会先基于最新会话内容给出即时答复，管理员也可以继续接管并补充处理。'
    : '当前会话不会自动发送 AI 回复，后续将只等待管理员人工处理，更适合需要人工判断的问题。'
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

function conversationTitle(conversation, isAdmin) {
  return isAdmin ? conversation.requesterName : '客服支持'
}

function conversationDescription(conversation, isAdmin) {
  if (!conversation) {
    return ''
  }
  if (isAdmin) {
    return `用户 ${conversation.requesterName} 的问题反馈`
  }
  return '向管理员反馈订单、审核、举报或账号相关问题'
}

function senderLabel(message, isAdmin) {
  if (message.self) {
    return isAdmin ? '我（管理员）' : '我'
  }
  return message.senderRole === 'ADMIN' ? '客服' : '用户'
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

function SupportModeSelector({
  value,
  disabled = false,
  onChange,
  title,
  description,
  helperText,
  showCurrentBadge = true,
}) {
  const normalizedValue = normalizeAiAssistantEnabled(value)

  return (
    <div className="panel inset support-mode-panel">
      <div className="support-mode-status">
        <div className="support-mode-copy">
          <p className="eyebrow">接待方式</p>
          <h3>{title}</h3>
          <p className="panel-copy">{description}</p>
        </div>
        {showCurrentBadge && (
          <span className={`summary-pill support-mode-pill ${supportModeVariant(normalizedValue)}`}>
            {supportModeLabel(normalizedValue)}
          </span>
        )}
      </div>

      <div className="support-mode-grid">
        {supportModeOptions.map((option) => {
          const active = normalizedValue === option.value

          return (
            <button
              className={active ? 'support-mode-option active' : 'support-mode-option'}
              disabled={disabled}
              key={option.label}
              onClick={() => onChange(option.value)}
              type="button"
            >
              <div className="support-mode-option-head">
                <strong>{option.label}</strong>
                <span className={`summary-pill support-mode-pill ${supportModeVariant(option.value)}`}>
                  {option.tag}
                </span>
              </div>
              <p>{option.description}</p>
              <small>{option.caption}</small>
            </button>
          )
        })}
      </div>

      {helperText && <p className="helper-text">{helperText}</p>}
    </div>
  )
}

export default function SupportPage() {
  const { isAdmin, token } = useAuth()
  const supportModeLabelForView = (aiAssistantEnabled) =>
    isAdmin
      ? normalizeAiAssistantEnabled(aiAssistantEnabled)
        ? 'AI自动回复开启'
        : 'AI自动回复关闭'
      : supportModeLabel(aiAssistantEnabled)
  const [conversations, setConversations] = useState([])
  const [selectedConversationId, setSelectedConversationId] = useState(null)
  const [selectedDetail, setSelectedDetail] = useState(null)
  const [draft, setDraft] = useState('')
  const [draftAiAssistantEnabled, setDraftAiAssistantEnabled] = useState(true)
  const [conversationKeyword, setConversationKeyword] = useState('')
  const [showArchivedRecords, setShowArchivedRecords] = useState(false)
  const [loadingList, setLoadingList] = useState(true)
  const [loadingDetail, setLoadingDetail] = useState(false)
  const [sending, setSending] = useState(false)
  const [updatingAiPreference, setUpdatingAiPreference] = useState(false)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [streamStatus, setStreamStatus] = useState(token ? 'connecting' : 'idle')
  const [mobileShowDetail, setMobileShowDetail] = useState(false)
  const streamRef = useRef(null)
  const reconnectTimerRef = useRef(null)
  const messageListRef = useRef(null)

  const handleSelectConversation = (conversationId) => {
    setSelectedConversationId(conversationId)
    setMobileShowDetail(true)
  }

  const handleBackToList = () => {
    setMobileShowDetail(false)
  }

  const mergeConversationSummary = (summary) => {
    if (!summary) {
      return
    }

    setConversations((current) =>
      sortConversations(
        current.some((item) => item.conversationId === summary.conversationId)
          ? current.map((item) => (item.conversationId === summary.conversationId ? summary : item))
          : [summary, ...current],
      ),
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
      const data = sortConversations(await request('/support/conversations'))
      setConversations(data)
      if (!silent) {
        setFeedback((current) => (current.type === 'danger' ? current : { type: '', text: '' }))
      }
      setSelectedConversationId((current) => {
        if (data.length === 0) {
          return null
        }
        if (current && data.some((item) => item.conversationId === current)) {
          return current
        }
        return data[0].conversationId
      })
    } catch (error) {
      if (!silent) {
        setConversations([])
        setSelectedConversationId(null)
        setSelectedDetail(null)
        setFeedback({ type: 'danger', text: error.message })
      }
    } finally {
      if (!silent) {
        setLoadingList(false)
      }
    }
  }

  const loadConversations = useEffectEvent(fetchConversations)

  const fetchConversationDetail = async (conversationId, { silent = false } = {}) => {
    if (!conversationId) {
      setSelectedDetail(null)
      return
    }

    if (!silent) {
      setLoadingDetail(true)
    }
    try {
      const data = await request(`/support/conversations/${conversationId}`)
      applyConversationDetail(data)
      if (!silent) {
        setFeedback((current) => (current.type === 'danger' ? current : { type: '', text: '' }))
      }
    } catch (error) {
      if (!silent) {
        setSelectedDetail(null)
        setFeedback({ type: 'danger', text: error.message })
      }
    } finally {
      if (!silent) {
        setLoadingDetail(false)
      }
    }
  }

  const loadConversationDetail = useEffectEvent(fetchConversationDetail)

  const handleRealtimeConversationUpdate = useEffectEvent((payload) => {
    loadConversations({ silent: true })
    if (payload?.conversationId && payload.conversationId === selectedConversationId) {
      loadConversationDetail(payload.conversationId, { silent: true })
    }
  })

  useEffect(() => {
    loadConversations()
  }, [])

  useEffect(() => {
    if (!selectedConversationId) {
      setSelectedDetail(null)
      return
    }
    loadConversationDetail(selectedConversationId)
  }, [selectedConversationId])

  useEffect(() => {
    if (!token) {
      setStreamStatus('idle')
      return undefined
    }

    let cancelled = false

    const clearReconnectTimer = () => {
      if (reconnectTimerRef.current) {
        window.clearTimeout(reconnectTimerRef.current)
        reconnectTimerRef.current = null
      }
    }

    const closeStream = () => {
      if (streamRef.current) {
        streamRef.current.close()
        streamRef.current = null
      }
    }

    const openStream = async () => {
      clearReconnectTimer()
      closeStream()
      setStreamStatus((current) => (current === 'live' ? current : 'connecting'))
      try {
        const streamToken = await request('/support/stream-token')
        if (cancelled) {
          return
        }

        const baseUrl = getApiBaseUrl()
        const stream = new EventSource(`${baseUrl}/support/stream?token=${encodeURIComponent(streamToken.token)}`)
        streamRef.current = stream

        stream.onopen = () => {
          if (!cancelled) {
            setStreamStatus('live')
          }
        }

        stream.addEventListener('support-conversation-updated', (event) => {
          if (cancelled) {
            return
          }

          let payload = null
          try {
            payload = JSON.parse(event.data)
          } catch {
            payload = null
          }

          handleRealtimeConversationUpdate(payload)
        })

        stream.onerror = () => {
          stream.close()
          if (streamRef.current === stream) {
            streamRef.current = null
          }
          if (cancelled) {
            return
          }
          setStreamStatus('retrying')
          reconnectTimerRef.current = window.setTimeout(() => {
            void openStream()
          }, 2000)
        }
      } catch {
        if (cancelled) {
          return
        }
        setStreamStatus('retrying')
        reconnectTimerRef.current = window.setTimeout(() => {
          void openStream()
        }, 2000)
      }
    }

    void openStream()

    return () => {
      cancelled = true
      clearReconnectTimer()
      closeStream()
    }
  }, [token])

  useEffect(() => {
    const timer = window.setInterval(() => {
      loadConversations({ silent: true })
      if (selectedConversationId) {
        loadConversationDetail(selectedConversationId, { silent: true })
      }
    }, 45000)

    return () => window.clearInterval(timer)
  }, [selectedConversationId])

  useEffect(() => {
    if (messageListRef.current) {
      messageListRef.current.scrollTop = messageListRef.current.scrollHeight
    }
  }, [selectedDetail?.messages?.length, selectedConversationId])

  const normalizedKeyword = conversationKeyword.trim().toLowerCase()
  const { visible: activeConversations, archived: archivedConversations } = splitArchivedRecords(
    conversations,
    isArchivedSupportConversation,
  )
  const archivedConversationCount = archivedConversations.length
  const conversationPool = showArchivedRecords ? conversations : activeConversations
  const visibleConversations = conversationPool.filter((conversation) => {
    if (!normalizedKeyword) {
      return true
    }
    return [
      conversation.requesterName,
      conversation.lastSenderName,
      conversation.lastMessagePreview,
    ].some((value) => value?.toLowerCase().includes(normalizedKeyword))
  })
  const visibleConversationIds = visibleConversations.map((conversation) => conversation.conversationId).join(',')
  const selectedConversationVisible =
    selectedConversationId != null &&
    visibleConversations.some((conversation) => conversation.conversationId === selectedConversationId)
  const firstVisibleConversationId = visibleConversations[0]?.conversationId ?? null
  const unreadConversationCount = conversationPool.filter((conversation) => (conversation.unreadCount ?? 0) > 0).length
  const unreadMessageCount = conversationPool.reduce((total, conversation) => total + (conversation.unreadCount ?? 0), 0)
  const needsReplyCount = unreadConversationCount
  const selectedConversation = selectedDetail?.conversation ?? null
  const selectedConversationAiEnabled = normalizeAiAssistantEnabled(selectedConversation?.aiAssistantEnabled)
  const selectedMessageCount = selectedDetail?.messages.length ?? 0
  const selectedConversationUnread = selectedConversation?.unreadCount ?? 0
  const visibleUnreadCount = visibleConversations.reduce((total, conversation) => total + (conversation.unreadCount ?? 0), 0)

  useEffect(() => {
    if (!selectedConversationId) {
      return
    }
    if (selectedConversationVisible) {
      return
    }
    setSelectedConversationId(firstVisibleConversationId)
  }, [selectedConversationId, selectedConversationVisible, firstVisibleConversationId, visibleConversationIds])

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!draft.trim()) {
      setFeedback({ type: 'danger', text: '请输入要发送的问题描述' })
      return
    }

    setSending(true)
    try {
      const creatingConversation = !selectedConversationId
      const data = selectedConversationId
        ? await request(`/support/conversations/${selectedConversationId}/messages`, {
            method: 'POST',
            body: { message: draft.trim() },
          })
        : await request('/support/conversations', {
            method: 'POST',
            body: {
              message: draft.trim(),
              aiAssistantEnabled: draftAiAssistantEnabled,
            },
          })

      applyConversationDetail(data)
      setSelectedConversationId(data.conversation.conversationId)
      setDraftAiAssistantEnabled(normalizeAiAssistantEnabled(data.conversation.aiAssistantEnabled))
      setDraft('')
      setFeedback({
        type: 'success',
        text: creatingConversation
          ? normalizeAiAssistantEnabled(data.conversation.aiAssistantEnabled)
            ? '客服会话已创建，AI 客服会先响应，管理员也会继续跟进'
            : '客服会话已创建，当前仅人工客服接待，管理员会尽快回复'
          : isAdmin
            ? '回复已发送给用户'
            : '消息已发送给客服',
      })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setSending(false)
    }
  }

  const handleAiPreferenceChange = async (aiAssistantEnabled) => {
    if (isAdmin || !selectedConversationId) {
      return
    }

    if (selectedConversationAiEnabled === aiAssistantEnabled) {
      return
    }

    setUpdatingAiPreference(true)
    try {
      const data = await request(`/support/conversations/${selectedConversationId}/ai-preference`, {
        method: 'PUT',
        body: { aiAssistantEnabled },
      })

      applyConversationDetail(data)
      setDraftAiAssistantEnabled(normalizeAiAssistantEnabled(data.conversation.aiAssistantEnabled))
      setFeedback({
        type: 'success',
        text: aiAssistantEnabled
          ? '已切换为 AI 客服优先，后续消息支持 AI 先回复'
          : '已切换为仅人工客服，后续消息将只等待管理员处理',
      })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setUpdatingAiPreference(false)
    }
  }

  const handleManualRefresh = () => {
    fetchConversations()
    if (selectedConversationId) {
      fetchConversationDetail(selectedConversationId)
    }
  }

  const currentTitle = selectedConversation ? conversationTitle(selectedConversation, isAdmin) : '客服支持'
  const activeMetrics = [
    ['可见会话', conversationPool.length, isAdmin ? '当前默认不展示归档联调会话' : '你已创建的客服会话数'],
    ['待处理会话', unreadConversationCount, isAdmin ? '优先查看未读会话' : '管理员尚未读到的新反馈'],
    ['未读消息', unreadMessageCount, '适合优先处理最新问题'],
    ['实时状态', streamStatusLabels[streamStatus], streamStatus === 'live' ? '消息将自动同步' : '建议保留页面等待恢复'],
  ]

  return (
    <section className={`page-stack support-page${mobileShowDetail ? ' mobile-detail-active' : ''}`}>
      <section className="panel ops-page-hero support-hero">
        <div className="ops-page-copy">
          <div>
            <p className="eyebrow">{isAdmin ? '客服会话' : '联系客服'}</p>
            <h1>{isAdmin ? '处理用户反馈与问题咨询' : '把问题直接发给管理员'}</h1>
            <p className="panel-copy">
              {isAdmin
                ? '把会话列表、实时连接状态和当前处理上下文放进一个工作台，管理员查看、切换和回复都更顺手。'
                : '如果你在下单、审核、举报、账号资料或系统使用上遇到问题，可以直接在这里联系管理员，也可以选择先由 AI 客服快速响应。'}
            </p>
          </div>

          <div className="summary-strip">
            <span>当前可见会话 {visibleConversations.length}</span>
            <span>当前可见未读 {visibleUnreadCount}</span>
            {selectedConversation && <span>当前会话消息 {selectedMessageCount}</span>}
            <span>同步状态：{streamStatusLabels[streamStatus]}</span>
          </div>

          {archivedConversationCount > 0 && (
            <div className="action-row print-hidden">
              <span className="summary-pill">
                {showArchivedRecords ? `已展开 ${archivedConversationCount} 条归档联调会话` : `默认已折叠 ${archivedConversationCount} 条归档联调会话`}
              </span>
              <button className="ghost-btn" onClick={() => setShowArchivedRecords((current) => !current)} type="button">
                {showArchivedRecords ? '隐藏归档记录' : `显示归档记录（${archivedConversationCount}）`}
              </button>
            </div>
          )}

          {isAdmin ? (
            <div className="ops-shortcut-grid">
              {adminShortcuts.map((item) => (
                <Link className="ops-shortcut-card" key={item.to} to={item.to}>
                  <strong>{item.title}</strong>
                  <p>{item.description}</p>
                </Link>
              ))}
            </div>
          ) : (
            <div className="panel inset ops-inline-card">
              <p className="eyebrow">提问建议</p>
              <h3>先选接待方式，再把背景说清楚</h3>
              <p className="panel-copy">你可以选择先让 AI 客服秒回，或者只等管理员人工处理；无论哪种模式，把订单号、时间点、报错提示和已尝试操作写清楚都会更高效。</p>
            </div>
          )}
        </div>

        <div className="ops-metric-grid">
          {activeMetrics.map(([label, value, hint]) => (
            <MetricCard hint={hint} key={label} label={label} value={value} />
          ))}
        </div>
      </section>

      <section className="panel message-hero support-workspace">
        <div className="section-header section-header-wrap">
          <div>
            <p className="eyebrow">会话工作台</p>
            <h2>{isAdmin ? '先看待处理，再进入对话' : '查看历史对话并继续沟通'}</h2>
            <p className="panel-copy">
              {isAdmin
                ? '左侧适合快速扫描待处理会话，右侧专注查看上下文和给出回复。'
                : '左侧查看历史会话，右侧继续和管理员沟通，也可以随时决定是否让 AI 客服先接入。'}
            </p>
          </div>
          <div className="action-row">
            <span className={`summary-pill support-stream-pill ${streamStatus}`}>{streamStatusLabels[streamStatus]}</span>
            <button className="ghost-btn" onClick={handleManualRefresh} type="button">
              手动刷新
            </button>
          </div>
        </div>

        <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

        <div className="chat-layout support-chat-layout">
          <aside className="panel inset chat-sidebar support-sidebar">
            <div className="support-sidebar-head">
              <div>
                <p className="eyebrow">会话列表</p>
                <h2>{isAdmin ? '用户反馈' : '我的客服会话'}</h2>
                <p className="panel-copy">
                  {isAdmin
                    ? '优先打开未读会话，能更快定位最新问题。'
                    : '这里会保留你和管理员、AI 客服的完整沟通记录。'}
                </p>
              </div>
              <div className="summary-strip">
                <span>当前范围 {conversationPool.length}</span>
                <span>待处理 {needsReplyCount}</span>
                <span>当前未读 {visibleUnreadCount}</span>
              </div>
            </div>

            {isAdmin && (
              <label>
                搜索会话
                <input
                  id="support-conversation-search"
                  name="supportConversationSearch"
                  onChange={(event) => setConversationKeyword(event.target.value)}
                  placeholder="搜索用户、最近发送人或消息摘要"
                  type="search"
                  value={conversationKeyword}
                />
              </label>
            )}

            {loadingList ? (
              <div className="loading-state">客服会话加载中...</div>
            ) : visibleConversations.length > 0 ? (
              <div className="chat-list">
                {visibleConversations.map((conversation) => (
                  <button
                    className={selectedConversationId === conversation.conversationId ? 'chat-list-item active' : 'chat-list-item'}
                    key={conversation.conversationId}
                    onClick={() => handleSelectConversation(conversation.conversationId)}
                    type="button"
                  >
                    <div className="chat-list-item-top">
                      <div>
                        <strong>{conversationTitle(conversation, isAdmin)}</strong>
                        <small>{formatDate(conversation.lastMessageTime || conversation.createTime)}</small>
                      </div>
                      {conversation.unreadCount > 0 && (
                        <span className="chat-unread-badge">{formatUnreadBadge(conversation.unreadCount)}</span>
                      )}
                    </div>

                    <div className="chat-list-item-preview">
                      <small>
                        {conversation.lastSenderName
                          ? `最近发送：${displaySenderName(conversation.lastSenderName, conversation.lastSenderRole)}`
                          : '等待新消息'}
                      </small>
                      <span className={`summary-pill support-mode-pill ${supportModeVariant(conversation.aiAssistantEnabled)}`}>
                        {supportModeLabelForView(conversation.aiAssistantEnabled)}
                      </span>
                    </div>

                    <div className="chat-list-item-meta">
                      <span>{conversationDescription(conversation, isAdmin)}</span>
                      <small>{conversation.lastMessagePreview || '会话已创建，等待发送第一条消息'}</small>
                    </div>
                  </button>
                ))}
              </div>
            ) : (
              <div className="empty-note">
                {archivedConversationCount > 0 && !showArchivedRecords
                  ? '当前仅剩归档联调会话，点击“显示归档记录”后可继续查看历史样例。'
                  : isAdmin
                    ? '当前还没有新的用户反馈'
                    : '还没有客服会话。你可以在右侧输入问题后发起第一条消息。'}
              </div>
            )}
          </aside>

          <div className="panel inset chat-main support-thread-panel">
            {loadingDetail ? (
              <div className="loading-state">客服会话加载中...</div>
            ) : selectedDetail ? (
              <div className="chat-thread-shell">
                <div className="chat-thread-header">
                  <div className="chat-thread-header-left">
                    <button
                      className="mobile-back-btn"
                      onClick={handleBackToList}
                      type="button"
                    >
                      ← 返回列表
                    </button>
                    <p className="eyebrow">{isAdmin ? '客服详情' : '在线客服'}</p>
                    <h2>{currentTitle}</h2>
                    <p className="panel-copy">{conversationDescription(selectedConversation, isAdmin)}</p>
                  </div>

                  <div className="chat-thread-actions">
                    <span className="summary-pill">创建于 {formatDate(selectedConversation.createTime)}</span>
                    <span className="summary-pill">消息 {selectedMessageCount}</span>
                    <span className={`summary-pill support-mode-pill ${supportModeVariant(selectedConversationAiEnabled)}`}>
                      {supportModeLabelForView(selectedConversationAiEnabled)}
                    </span>
                    {selectedConversation.lastSenderName && (
                      <span className="summary-pill">
                        最近发送：{displaySenderName(selectedConversation.lastSenderName, selectedConversation.lastSenderRole)}
                      </span>
                    )}
                  </div>
                </div>

                <div className="panel inset support-thread-summary">
                  <div className="summary-strip">
                    <span>当前未读 {selectedConversationUnread}</span>
                    <span>同步状态 {streamStatusLabels[streamStatus]}</span>
                    {selectedConversation.lastMessageTime && <span>最后更新 {formatDate(selectedConversation.lastMessageTime)}</span>}
                  </div>
                  <p className="helper-text">
                    {isAdmin
                      ? '建议优先处理最近由用户发起且未读的消息，必要时再切到订单中心或管理后台补充上下文。'
                      : '对话会保留完整上下文，新的管理员或 AI 回复会自动同步到这里。'}
                  </p>
                </div>

                {!isAdmin && (
                  <SupportModeSelector
                    description="你可以随时切换是否让 AI 客服先参与当前对话；切换后会立即影响后续自动回复。"
                    disabled={updatingAiPreference}
                    helperText={supportModeDescription(selectedConversationAiEnabled)}
                    onChange={handleAiPreferenceChange}
                    title={selectedConversationAiEnabled ? '当前由 AI 客服优先接待' : '当前仅人工客服接待'}
                    value={selectedConversationAiEnabled}
                  />
                )}

                <div className="chat-message-list" ref={messageListRef}>
                  {selectedDetail.messages.length > 0 ? (
                    selectedDetail.messages.map((message) => {
                      const isAssistant = !message.self && isAiSupportSender(message.senderName, message.senderRole)
                      const className = [
                        'chat-message',
                        message.self ? 'self' : '',
                        isAssistant ? 'assistant' : '',
                      ].filter(Boolean).join(' ')

                      return (
                        <article className={className} key={message.messageId}>
                          <div className="chat-message-meta">
                            <strong>{message.self ? senderLabel(message, isAdmin) : displaySenderName(message.senderName, message.senderRole)}</strong>
                            <small>{formatDate(message.createTime)}</small>
                          </div>
                          <p>{message.messageText}</p>
                          {isAssistant && <small className="chat-agent-indicator">由 AI 客服辅助生成</small>}
                          {message.self && message.readByCounterparty && <small className="chat-read-indicator">对方已读</small>}
                        </article>
                      )
                    })
                  ) : (
                    <div className="empty-note">当前会话还没有消息</div>
                  )}
                </div>

                <form className="chat-composer" onSubmit={handleSubmit}>
                  <label>
                    {isAdmin ? '回复内容' : '问题描述'}
                    <textarea
                      id={isAdmin ? 'support-admin-reply' : 'support-user-message'}
                      maxLength="1000"
                      name={isAdmin ? 'supportAdminReply' : 'supportUserMessage'}
                      onChange={(event) => setDraft(event.target.value)}
                      placeholder={isAdmin ? '输入管理员回复内容' : '请尽量把问题背景、操作步骤和报错现象描述清楚'}
                      rows="5"
                      value={draft}
                    />
                  </label>
                  <div className="chat-composer-footer">
                    <small>
                      {isAdmin
                        ? '回复后，用户会在客服会话里看到你的消息；AI 客服回复也会继续补充上下文。'
                        : '发送后管理员会在客服会话里直接回复你，AI 客服也可能先行给出建议。'}
                    </small>
                    <button className="primary-btn" disabled={sending} type="submit">
                      {sending ? '发送中...' : '发送消息'}
                    </button>
                  </div>
                </form>
              </div>
            ) : (
              <div className="chat-intro-card support-empty-card">
                  <div>
                    <p className="eyebrow">{isAdmin ? '客服处理' : '发起会话'}</p>
                    <h2>{isAdmin ? '选择一条用户反馈开始处理' : '创建你的第一条客服会话'}</h2>
                    <p className="panel-copy">
                      {isAdmin
                        ? '左侧会显示所有普通用户提交的问题，打开任意一条后即可直接回复。'
                        : '如果你暂时没有客服会话，可以先选择接待方式，再发送第一条消息；系统会按你的选择自动创建客服会话。'}
                    </p>
                  </div>

                {!isAdmin && (
                  <form className="chat-composer" onSubmit={handleSubmit}>
                    <SupportModeSelector
                      description="发送第一条消息前，先决定是否希望由 AI 客服先给出回复。创建后也可以随时再切换。"
                      disabled={sending}
                      helperText={supportModeDescription(draftAiAssistantEnabled)}
                      onChange={setDraftAiAssistantEnabled}
                      title={draftAiAssistantEnabled ? '准备创建 AI 客服优先的会话' : '准备创建仅人工客服的会话'}
                      value={draftAiAssistantEnabled}
                    />
                    <label>
                      问题描述
                      <textarea
                        id="support-create-message"
                        maxLength="1000"
                        name="supportCreateMessage"
                        onChange={(event) => setDraft(event.target.value)}
                        placeholder="例如：订单支付后状态没有更新、商品审核被驳回想了解原因、举报记录找不到入口等"
                        rows="6"
                        value={draft}
                      />
                    </label>
                    <div className="chat-composer-footer">
                      <small>
                        第一条消息发出后，会按当前选择创建客服会话。
                        {draftAiAssistantEnabled ? ' AI 客服可能先回复，管理员也会继续跟进。' : ' 后续消息将只等待管理员人工处理。'}
                      </small>
                      <button className="primary-btn" disabled={sending} type="submit">
                        {sending ? '创建中...' : '发起客服会话'}
                      </button>
                    </div>
                  </form>
                )}
              </div>
            )}
          </div>
        </div>
      </section>
    </section>
  )
}

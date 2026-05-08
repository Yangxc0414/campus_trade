import { useCallback, useEffect, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { request } from '../api/client'
import ActionModal from '../components/ActionModal'
import FeedbackNotice from '../components/FeedbackNotice'
import {
  auditActionLabel,
  auditExecutionLabel,
  compactDecisionId,
  confidenceLabel,
  formatDate,
  modelDisplayName,
  readableOrFallback,
} from '../lib/format'

const DEFAULT_BOOTSTRAP_PROMPT = '现在需要处理什么'
const fallbackPrompts = [
  DEFAULT_BOOTSTRAP_PROMPT,
  '帮我审核举报',
  '帮我审核商品',
  '帮我做平台商品洞察',
  '帮我分析卖家风险',
  '帮我查询数据库和 AI Agent 状态',
]

function MetricCard({ label, value, hint }) {
  return (
    <div className="stat-card agent-metric-card">
      <span>{label}</span>
      <strong>{value}</strong>
      <small>{hint}</small>
    </div>
  )
}

function ListBlock({ title, items, emptyText = '暂无' }) {
  if (!items?.length) {
    return (
      <div className="agent-list-block">
        <strong>{title}</strong>
        <p>{emptyText}</p>
      </div>
    )
  }

  return (
    <div className="agent-list-block">
      <strong>{title}</strong>
      <div className="message-list">
        {items.map((item) => (
          <p key={`${title}-${item}`}>{item}</p>
        ))}
      </div>
    </div>
  )
}

const TASK_FILTERS = [
  { id: 'ALL', label: '全部任务' },
  { id: 'URGENT', label: '优先处理' },
  { id: 'REPORT_REVIEW', label: '举报' },
  { id: 'PRODUCT_REVIEW', label: '商品' },
  { id: 'SUPPORT_CONVERSATION', label: '客服' },
  { id: 'ACTIVE_NOTICE', label: '公告' },
]

const TASK_TYPE_ORDER = {
  REPORT_REVIEW: 1,
  SUPPORT_CONVERSATION: 2,
  PRODUCT_REVIEW: 3,
  ACTIVE_NOTICE: 4,
}

const TASK_TYPE_META = {
  REPORT_REVIEW: {
    label: '举报审核',
    tone: 'danger',
    hint: '优先核实争议描述、违规线索和用户投诉。',
    destinationLabel: '管理后台',
  },
  PRODUCT_REVIEW: {
    label: '商品审核',
    tone: 'info',
    hint: '检查内容合规性、成色说明和上架风险。',
    destinationLabel: '管理后台',
  },
  SUPPORT_CONVERSATION: {
    label: '客服跟进',
    tone: 'warning',
    hint: '适合先生成草稿，再决定是否人工接管。',
    destinationLabel: '客服会话',
  },
  ACTIVE_NOTICE: {
    label: '公告检查',
    tone: 'neutral',
    hint: '适合巡检展示状态、文案准确性和发布时间。',
    destinationLabel: '管理后台',
  },
}

function buildTaskPrompt(task) {
  if (task.taskType === 'REPORT_REVIEW') {
    return `帮我审核举报 ${task.targetId}`
  }
  if (task.taskType === 'PRODUCT_REVIEW') {
    return `帮我审核商品 ${task.targetId}`
  }
  if (task.taskType === 'SUPPORT_CONVERSATION') {
    return `帮我回复客服会话 ${task.targetId}`
  }
  return `继续跟进 ${task.title}`
}

function matchesTaskFilter(task, filterId) {
  if (filterId === 'ALL') {
    return true
  }
  if (filterId === 'URGENT') {
    return Boolean(task.urgent)
  }
  return task.taskType === filterId
}

function countTasks(taskCards, filterId) {
  return taskCards.filter((task) => matchesTaskFilter(task, filterId)).length
}

function taskMeta(taskType) {
  return (
    TASK_TYPE_META[taskType] ?? {
      label: taskType,
      tone: 'neutral',
      hint: '可交给 Agent 继续拆解下一步。',
      destinationLabel: '工作台',
    }
  )
}

function TaskCard({ task, onRun }) {
  const prompt = buildTaskPrompt(task)
  const meta = taskMeta(task.taskType)

  return (
    <div className={task.urgent ? 'panel inset agent-task-card urgent' : 'panel inset agent-task-card'}>
      <div className="agent-task-card-top">
        <div className="agent-task-badges">
          <span className={`agent-task-type-pill ${meta.tone}`}>{meta.label}</span>
          {task.urgent && <span className="agent-task-priority-pill">优先处理</span>}
        </div>
        <span className={task.urgent ? 'summary-pill danger' : 'summary-pill'}>{task.status}</span>
      </div>
      <div className="agent-task-card-head">
        <div>
          <h3>{task.title}</h3>
          <p>{task.description}</p>
        </div>
      </div>
      <div className="agent-task-meta-grid">
        <div className="agent-task-meta-item">
          <span>目标</span>
          <strong>{task.targetId ? `#${task.targetId}` : '综合任务'}</strong>
        </div>
        <div className="agent-task-meta-item">
          <span>建议入口</span>
          <strong>{meta.destinationLabel}</strong>
        </div>
        <div className="agent-task-meta-item agent-task-meta-item-wide">
          <span>处理建议</span>
          <strong>{meta.hint}</strong>
        </div>
      </div>
      <div className="agent-task-prompt-preview">
        <span>点击后将发送以下指令给 Agent</span>
        <code>{prompt}</code>
      </div>
      <div className="action-row agent-task-card-actions">
        <button className="primary-btn" onClick={() => onRun(prompt)} type="button">
          交给 Agent
        </button>
        <Link className="ghost-btn" to={task.targetPath || '/ops-workbench'}>
          打开页面
        </Link>
      </div>
    </div>
  )
}

function SessionCard({ active, session, onSelect }) {
  const title = readableOrFallback(session.title, `Agent 会话 #${session.sessionId}`)
  const preview = readableOrFallback(session.lastMessagePreview, '等待第一条消息')

  return (
    <button
      className={active ? 'agent-session-card active' : 'agent-session-card'}
      onClick={() => onSelect(session.sessionId)}
      type="button"
    >
      <div className="agent-session-meta">
        <strong>{title}</strong>
        <small>{formatDate(session.lastMessageTime || session.createTime)}</small>
      </div>
      <p>{preview}</p>
      <span className="summary-pill">{session.messageCount} 条消息</span>
    </button>
  )
}

function formatSellerTargets(targets) {
  return (targets ?? []).map(
    (target) => `${target.username} · 信任分 ${target.trustScore} · 订单 ${target.sellerOrderCount}`,
  )
}

function AssistantPayloadSections({ payload, onApply, onPrompt }) {
  if (!payload) {
    return null
  }

  if (payload.auditSuggestion) {
    const suggestion = payload.auditSuggestion
    return (
      <div className="agent-structured-stack">
        <div className="panel inset agent-structured-card">
          <div className="section-header">
            <div>
              <p className="eyebrow">智能审核模型</p>
              <h3>
                {suggestion.entityType === 'REPORT' ? '举报处理建议' : '商品审核建议'} #{suggestion.targetId}
              </h3>
            </div>
            <span className="summary-pill">{auditActionLabel(suggestion.recommendedAction)}</span>
          </div>
          <p className="panel-copy">{suggestion.summary}</p>
          <ListBlock title="判断依据" items={suggestion.decisionReasons} emptyText="模型没有补充额外依据" />
          <ListBlock title="风险提示" items={suggestion.riskFlags} emptyText="当前没有额外风险提示" />
          <ListBlock title="缺失信息" items={suggestion.missingInformation} emptyText="当前信息已基本够用" />
          <div className="summary-strip agent-summary-strip">
            <span>{compactDecisionId(suggestion.decisionId)}</span>
            <span>{modelDisplayName(suggestion.model)}</span>
            <span>{confidenceLabel(suggestion.confidence)}</span>
            <span>{suggestion.canApplyDirectly ? '可直接执行' : '建议人工复核'}</span>
          </div>
          <div className="action-row agent-inline-actions">
            {payload.action && (
              <button className="primary-btn" onClick={() => onApply(payload)} type="button">
                执行建议
              </button>
            )}
            <button
              className="ghost-btn"
              onClick={() =>
                onPrompt(
                  suggestion.entityType === 'REPORT'
                    ? `再解释一下举报 ${suggestion.targetId} 的处理理由`
                    : `再解释一下商品 ${suggestion.targetId} 的审核理由`,
                )
              }
              type="button"
            >
              继续追问
            </button>
          </div>
        </div>
      </div>
    )
  }

  if (payload.productInsight) {
    const insight = payload.productInsight
    return (
      <div className="agent-structured-stack">
        <div className="panel inset agent-structured-card">
          <div className="section-header">
            <div>
              <p className="eyebrow">商品洞察助手</p>
              <h3>平台商品洞察</h3>
            </div>
            <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
          </div>
          <p className="panel-copy">{insight.summary}</p>
          <p className="agent-secondary-copy">{insight.marketPulse}</p>
          <ListBlock title="热销信号" items={insight.hotSignals} />
          <ListBlock title="滞销信号" items={insight.slowSignals} />
          <ListBlock title="分类信号" items={insight.categorySignals} />
          <ListBlock title="建议动作" items={insight.actionSuggestions} />
        </div>
      </div>
    )
  }

  if (payload.sellerInsight) {
    const insight = payload.sellerInsight
    return (
      <div className="agent-structured-stack">
        <div className="panel inset agent-structured-card">
          <div className="section-header">
            <div>
              <p className="eyebrow">卖家画像助手</p>
              <h3>卖家画像与风险分布</h3>
            </div>
            <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
          </div>
          <p className="panel-copy">{insight.summary}</p>
          <p className="agent-secondary-copy">{insight.reputationPulse}</p>
          <div className="summary-strip agent-summary-strip">
            <span>样本用户 {insight.matchedUserCount}</span>
            <span>分析卖家 {insight.analyzedSellerCount}</span>
            <span>高信任卖家 {insight.highTrustSellerCount}</span>
            <span>风险卖家 {insight.riskSellerCount}</span>
          </div>
          <ListBlock title="正向信号" items={insight.strongSignals} />
          <ListBlock title="风险信号" items={insight.riskSignals} />
          <ListBlock title="样本提醒" items={insight.sampleSignals} />
          <ListBlock title="重点高信任卖家" items={formatSellerTargets(insight.strongSellerTargets)} />
          <ListBlock title="重点风险卖家" items={formatSellerTargets(insight.riskSellerTargets)} />
          <ListBlock title="建议动作" items={insight.actionSuggestions} />
        </div>
      </div>
    )
  }

  if (payload.oracleInsight) {
    const insight = payload.oracleInsight
    return (
      <div className="agent-structured-stack">
        <div className="panel inset agent-structured-card">
          <div className="section-header">
            <div>
              <p className="eyebrow">数据库洞察助手</p>
              <h3>数据库与 Agent 联动分析</h3>
            </div>
            <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
          </div>
          <p className="panel-copy">{insight.summary}</p>
          <p className="agent-secondary-copy">{insight.answer}</p>
          <ListBlock title="关键发现" items={insight.keyFindings} />
          <ListBlock title="建议动作" items={insight.actionSuggestions} />
          <ListBlock title="风险提示" items={insight.riskFlags} />
          <div className="agent-tool-grid">
            {(insight.toolCalls ?? []).map((toolCall) => (
              <div className="agent-tool-card" key={`${toolCall.toolName}-${toolCall.displayName}`}>
                <strong>{toolCall.displayName}</strong>
                <p>{toolCall.purpose}</p>
                <small>
                  行数 {toolCall.rowCount} · 对象 {(toolCall.oracleObjects ?? []).join(' / ') || '无'}
                </small>
              </div>
            ))}
          </div>
        </div>
      </div>
    )
  }

  if (payload.supportReply) {
    const reply = payload.supportReply
    return (
      <div className="agent-structured-stack">
        <div className="panel inset agent-structured-card">
          <div className="section-header">
            <div>
              <p className="eyebrow">客服回复助手</p>
              <h3>客服回复草稿</h3>
            </div>
            <span className="summary-pill">{confidenceLabel(reply.confidence)}</span>
          </div>
          <ListBlock title="问题总结" items={reply.issueSummary ? [reply.issueSummary] : []} />
          <div className="agent-draft-block">
            <strong>回复草稿</strong>
            <p>{reply.replyDraft}</p>
          </div>
          <ListBlock title="待补充信息" items={reply.missingInformation} emptyText="当前没有额外待补充项" />
          <ListBlock title="风险提示" items={reply.riskFlags} emptyText="当前没有额外风险提示" />
        </div>
      </div>
    )
  }

  return null
}

function latestPayloadFromMessages(messages) {
  return [...messages].reverse().find((message) => Boolean(message.payload))?.payload ?? null
}

function roleLabel(role) {
  if (role === 'USER') {
    return '你'
  }
  if (role === 'SYSTEM') {
    return '执行记录'
  }
  return 'Agent Desk'
}

function messageClassName(role) {
  if (role === 'USER') {
    return 'agent-message user'
  }
  if (role === 'SYSTEM') {
    return 'agent-message system'
  }
  return 'agent-message assistant'
}

function executionSummary(execution) {
  const targetType = execution.entityType === 'REPORT' ? '举报' : '商品'
  return `${targetType} #${execution.targetId} 已按建议执行，结果状态：${execution.resultStatus}。执行备注：${execution.appliedNote || '无'}`
}

export default function AgentDeskPage() {
  const [sessions, setSessions] = useState([])
  const [activeSessionId, setActiveSessionId] = useState(null)
  const [messages, setMessages] = useState([])
  const [snapshot, setSnapshot] = useState(null)
  const [draft, setDraft] = useState('')
  const [loading, setLoading] = useState(false)
  const [sessionLoading, setSessionLoading] = useState(false)
  const [bootstrapping, setBootstrapping] = useState(false)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [pendingExecution, setPendingExecution] = useState(null)
  const [applying, setApplying] = useState(false)
  const [taskFilter, setTaskFilter] = useState('ALL')
  const initializedRef = useRef(false)
  const chatPanelRef = useRef(null)
  const chatThreadRef = useRef(null)

  const latestSnapshot = snapshot ?? latestPayloadFromMessages(messages)
  const backlog = latestSnapshot?.backlog ?? null
  const taskCards = latestSnapshot?.taskCards ?? []
  const suggestedPrompts =
    latestSnapshot?.suggestedPrompts?.length ? latestSnapshot.suggestedPrompts : fallbackPrompts
  const activeSession = sessions.find((session) => session.sessionId === activeSessionId) ?? null
  const busy = loading || sessionLoading || bootstrapping
  const orderedTaskCards = [...taskCards].sort((left, right) => {
    const urgentDelta = Number(Boolean(right.urgent)) - Number(Boolean(left.urgent))
    if (urgentDelta !== 0) {
      return urgentDelta
    }

    const typeDelta = (TASK_TYPE_ORDER[left.taskType] ?? 99) - (TASK_TYPE_ORDER[right.taskType] ?? 99)
    if (typeDelta !== 0) {
      return typeDelta
    }

    return String(left.title ?? '').localeCompare(String(right.title ?? ''), 'zh-CN')
  })
  const visibleTaskCards = orderedTaskCards.filter((task) => matchesTaskFilter(task, taskFilter))
  const activeTaskFilter = TASK_FILTERS.find((filter) => filter.id === taskFilter) ?? TASK_FILTERS[0]
  const urgentTaskCount = countTasks(orderedTaskCards, 'URGENT')
  const lastMessageId = messages.at(-1)?.messageId ?? null

  const scrollChatThreadToBottom = useCallback((behavior = 'auto') => {
    window.requestAnimationFrame(() => {
      const thread = chatThreadRef.current
      if (!thread) {
        return
      }
      if (typeof thread.scrollTo === 'function') {
        thread.scrollTo({ top: thread.scrollHeight, behavior })
      } else {
        thread.scrollTop = thread.scrollHeight
      }
    })
  }, [])

  const revealChatPanel = useCallback(() => {
    chatPanelRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    scrollChatThreadToBottom('smooth')
  }, [scrollChatThreadToBottom])

  const refreshSnapshot = useCallback(async (sessionId = activeSessionId, { silent = false } = {}) => {
    if (!sessionId) {
      return null
    }

    if (!silent) {
      setLoading(true)
    }

    try {
      const data = await request('/ai/agent-orchestrator/chat', {
        method: 'POST',
        body: { sessionId, message: '' },
      })
      setSnapshot(data)
      return data
    } catch (error) {
      if (!silent) {
        setFeedback({ type: 'danger', text: error.message })
      }
      return null
    } finally {
      if (!silent) {
        setLoading(false)
      }
    }
  }, [activeSessionId])

  const loadSession = useCallback(async (sessionId, { refreshSidebar = false } = {}) => {
    if (!sessionId) {
      setActiveSessionId(null)
      setMessages([])
      setSnapshot(null)
      return
    }

    setSessionLoading(true)
    try {
      const requests = [request(`/ai/agent-orchestrator/sessions/${sessionId}`)]
      if (refreshSidebar) {
        requests.push(request('/ai/agent-orchestrator/sessions'))
      }

      const [detail, sessionList] = await Promise.all(requests)

      if (sessionList) {
        setSessions(sessionList ?? [])
      }
      setActiveSessionId(detail.summary?.sessionId ?? sessionId)
      setMessages(detail.messages ?? [])
      setSnapshot(detail.latestSnapshot ?? null)
      setFeedback({ type: '', text: '' })
      void refreshSnapshot(detail.summary?.sessionId ?? sessionId, { silent: true })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setSessionLoading(false)
    }
  }, [refreshSnapshot])

  const reloadSessionState = useCallback(async (sessionId) => {
    if (!sessionId) {
      return
    }
    await loadSession(sessionId, { refreshSidebar: true })
  }, [loadSession])

  const sendPrompt = useCallback(async (message, { sessionId = activeSessionId, revealChat = false } = {}) => {
    const nextMessage = message.trim()
    if (nextMessage && revealChat) {
      revealChatPanel()
    }
    if (!nextMessage || loading) {
      return
    }

    setLoading(true)
    try {
      const data = await request('/ai/agent-orchestrator/chat', {
        method: 'POST',
        body: { sessionId, message: nextMessage },
      })
      await reloadSessionState(data.sessionId ?? sessionId)
      setFeedback({ type: '', text: '' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  }, [activeSessionId, loading, reloadSessionState, revealChatPanel])

  const startNewSession = useCallback(async () => {
    if (loading) {
      return
    }

    setDraft('')
    setLoading(true)
    try {
      const data = await request('/ai/agent-orchestrator/chat', {
        method: 'POST',
        body: { message: DEFAULT_BOOTSTRAP_PROMPT },
      })
      await reloadSessionState(data.sessionId)
      setFeedback({ type: 'success', text: '已创建新的 Agent 会话。' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  }, [loading, reloadSessionState])

  useEffect(() => {
    if (initializedRef.current) {
      return
    }
    initializedRef.current = true

    const bootstrap = async () => {
      setBootstrapping(true)
      try {
        const sessionList = await request('/ai/agent-orchestrator/sessions')
        setSessions(sessionList ?? [])

        if (sessionList?.length) {
          await loadSession(sessionList[0].sessionId)
        } else {
          await startNewSession()
        }
      } catch (error) {
        setFeedback({ type: 'danger', text: error.message })
      } finally {
        setBootstrapping(false)
      }
    }

    void bootstrap()
  }, [loadSession, startNewSession])

  useEffect(() => {
    scrollChatThreadToBottom()
  }, [activeSessionId, busy, lastMessageId, messages.length, scrollChatThreadToBottom])

  const handleSubmit = (event) => {
    event.preventDefault()
    const nextDraft = draft.trim()
    if (!nextDraft) {
      return
    }
    setDraft('')
    void sendPrompt(nextDraft)
  }

  const handleOpenExecution = (payload) => {
    if (!payload?.action || !payload?.auditSuggestion) {
      return
    }

    setPendingExecution({
      sessionId: payload.sessionId ?? activeSessionId,
      action: payload.action,
      auditSuggestion: payload.auditSuggestion,
      note: payload.action.suggestedNote || payload.auditSuggestion.suggestedNote || '',
    })
  }

  const handleConfirmExecution = async () => {
    if (!pendingExecution) {
      return
    }

    setApplying(true)
    try {
      const execution = await request(pendingExecution.action.applyPath, {
        method: 'POST',
        body: {
          confirmedAction: pendingExecution.action.confirmedAction,
          finalNote: pendingExecution.note,
        },
      })

      if (pendingExecution.sessionId) {
        await request(`/ai/agent-orchestrator/sessions/${pendingExecution.sessionId}/notes`, {
          method: 'POST',
          body: { message: executionSummary(execution) },
        })
        await reloadSessionState(pendingExecution.sessionId)
      }

      await refreshSnapshot(pendingExecution.sessionId, { silent: true })
      setPendingExecution(null)
      setFeedback({ type: 'success', text: 'Agent 建议已执行，数据库与会话记录已同步更新。' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setApplying(false)
    }
  }

  return (
    <section className="page-stack agent-desk-page">
      <section className="panel ops-page-hero agent-desk-hero">
        <div className="ops-page-copy">
          <div>
            <p className="eyebrow">Admin Agent Desk</p>
            <h1>对话式 Agent 工作台</h1>
            <p className="panel-copy">
              这里把数据库待办、LLM 路由、审核 Agent、洞察 Agent 和执行入口放到同一个窗口里。
              你可以先问“现在需要处理什么”，再继续让它去审举报、审商品、做洞察或查 Oracle。
            </p>
          </div>
          <div className="summary-strip">
            <span>数据库先取数，再交给 Agent 判断</span>
            <span>审核建议支持确认后执行</span>
            <span>会话与执行记录会落到数据库</span>
          </div>
        </div>
      </section>

      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <div className="agent-desk-layout">
        <aside className="panel inset agent-desk-sidebar">
          <div className="agent-sidebar-section">
            <div className="section-header">
              <div>
                <p className="eyebrow">会话记录</p>
                <h2>历史会话</h2>
              </div>
              <div className="action-row agent-sidebar-actions">
                <button className="primary-btn" onClick={() => void startNewSession()} type="button">
                  新建会话
                </button>
                <Link className="ghost-btn" to="/ops-workbench">
                  返回工作台
                </Link>
              </div>
            </div>
            <div className="agent-session-list">
              {sessions.length > 0 ? (
                sessions.map((session) => (
                  <SessionCard
                    active={session.sessionId === activeSessionId}
                    key={session.sessionId}
                    onSelect={(sessionId) => void loadSession(sessionId)}
                    session={session}
                  />
                ))
              ) : (
                <div className="empty-note">当前还没有会话，点击“新建会话”即可开始。</div>
              )}
            </div>
          </div>
        </aside>

        <div className="agent-desk-main">
          <section className="agent-desk-overview-grid">
            <div className="panel inset agent-overview-panel">
              <div className="section-header">
                <div>
                  <p className="eyebrow">待办概览</p>
                  <h2>当前待办</h2>
                </div>
              </div>
              <div className="ops-metric-grid agent-metric-grid">
                <MetricCard label="待处理举报" value={backlog?.pendingReportCount ?? '--'} hint="通常优先级最高" />
                <MetricCard label="待审商品" value={backlog?.pendingProductCount ?? '--'} hint="可直接转审核 Agent" />
                <MetricCard label="客服未读" value={backlog?.supportUnreadCount ?? '--'} hint="适合并行跟进" />
                <MetricCard label="有效公告" value={backlog?.activeNoticeCount ?? '--'} hint="适合顺带检查" />
              </div>
              <div className="message-list agent-highlight-list">
                {(backlog?.highlights ?? []).map((item) => (
                  <p key={item}>{item}</p>
                ))}
              </div>
            </div>

            <div className="panel inset agent-overview-panel">
              <div className="section-header">
                <div>
                  <p className="eyebrow">快捷指令</p>
                  <h2>快捷指令</h2>
                </div>
              </div>
              <div className="chip-row agent-prompt-grid">
                {suggestedPrompts.map((prompt) => (
                  <button className="ghost-btn" key={prompt} onClick={() => void sendPrompt(prompt, { revealChat: true })} type="button">
                    {prompt}
                  </button>
                ))}
              </div>
            </div>
          </section>

          <section className="panel inset agent-task-panel">
            <div className="section-header">
              <div>
                <p className="eyebrow">候选任务</p>
                <h2>候选任务</h2>
              </div>
              <span className="agent-task-panel-note">优先任务已置顶，可按类型筛选</span>
            </div>
            <div className="agent-task-overview">
              <div className="agent-task-overview-card">
                <span>总任务</span>
                <strong>{orderedTaskCards.length}</strong>
                <small>来自当前待办快照</small>
              </div>
              <div className="agent-task-overview-card urgent">
                <span>优先任务</span>
                <strong>{urgentTaskCount}</strong>
                <small>建议先处理举报与客服</small>
              </div>
              <div className="agent-task-overview-card">
                <span>当前筛选</span>
                <strong>{visibleTaskCards.length}</strong>
                <small>{activeTaskFilter.label}</small>
              </div>
            </div>
            <div className="chip-row agent-task-filters">
              {TASK_FILTERS.map((filter) => (
                <button
                  className={taskFilter === filter.id ? 'chip active' : 'chip'}
                  key={filter.id}
                  onClick={() => setTaskFilter(filter.id)}
                  type="button"
                >
                  <span>{filter.label}</span>
                  <span className="agent-filter-count">{countTasks(orderedTaskCards, filter.id)}</span>
                </button>
              ))}
            </div>
            <div className="agent-task-list">
              {visibleTaskCards.length > 0 ? (
                visibleTaskCards.map((task) => (
                  <TaskCard
                    key={`${task.taskType}-${task.targetId ?? task.title}`}
                    onRun={(prompt) => void sendPrompt(prompt, { revealChat: true })}
                    task={task}
                  />
                ))
              ) : (
                <div className="empty-note">
                  当前筛选下没有任务，可切换到“全部任务”查看其他待办。
                </div>
              )}
            </div>
          </section>

          <section className="panel agent-chat-panel" ref={chatPanelRef}>
            <div className="section-header">
              <div>
                <p className="eyebrow">对话内容</p>
                <h2>{readableOrFallback(activeSession?.title, 'Agent 会话')}</h2>
              </div>
              <span className="summary-pill">
                {activeSession ? `${activeSession.messageCount} 条消息` : '未选中会话'}
              </span>
            </div>

            <div className="agent-chat-thread" ref={chatThreadRef}>
              {messages.map((message) => (
                <div className={messageClassName(message.role)} key={message.messageId}>
                  <div className="agent-message-meta">
                    <span>{roleLabel(message.role)}</span>
                    {message.createdAt && <small>{formatDate(message.createdAt)}</small>}
                  </div>
                  <div className="agent-message-bubble">
                    <p>{message.text}</p>
                  </div>
                  {message.role === 'ASSISTANT' && (
                    <AssistantPayloadSections
                      onApply={handleOpenExecution}
                      onPrompt={(prompt) => void sendPrompt(prompt, { revealChat: true })}
                      payload={message.payload}
                    />
                  )}
                </div>
              ))}

              {busy && (
                <div className="agent-message assistant loading">
                  <div className="agent-message-meta">
                    <span>Agent Desk</span>
                    <small>处理中</small>
                  </div>
                  <div className="agent-message-bubble">
                    <p>正在读取数据库并调用对应 Agent，请稍等...</p>
                  </div>
                </div>
              )}

              {!busy && messages.length === 0 && (
                <div className="empty-note agent-empty-stack">
                  选中一条历史会话，或者新建一个会话开始对话。
                </div>
              )}
            </div>

            <form className="agent-chat-composer" onSubmit={handleSubmit}>
              <label className="agent-chat-input">
                <span className="eyebrow">给 Agent 下指令</span>
                <textarea
                  name="agentDeskMessage"
                  onChange={(event) => setDraft(event.target.value)}
                  placeholder="例如：现在需要处理什么 / 帮我审核举报 43 / 帮我做平台商品洞察"
                  rows="3"
                  value={draft}
                />
              </label>
              <div className="action-row agent-composer-actions">
                <button className="ghost-btn" onClick={() => void refreshSnapshot()} type="button">
                  刷新待办
                </button>
                <button className="primary-btn" disabled={busy} type="submit">
                  {busy ? '处理中...' : '发送给 Agent'}
                </button>
              </div>
            </form>
          </section>
        </div>
      </div>

      <ActionModal
        cancelLabel="暂不执行"
        confirmLabel="确认执行"
        description={
          pendingExecution
            ? `将对 ${pendingExecution.auditSuggestion.entityType === 'REPORT' ? '举报' : '商品'} #${pendingExecution.auditSuggestion.targetId} 执行${auditExecutionLabel(pendingExecution.action.confirmedAction)}。`
            : ''
        }
        loading={applying}
        noteLabel="执行备注"
        notePlaceholder="可按需要调整最终执行备注"
        noteValue={pendingExecution?.note ?? ''}
        onClose={() => !applying && setPendingExecution(null)}
        onConfirm={() => void handleConfirmExecution()}
        onNoteChange={(value) =>
          setPendingExecution((current) => (current ? { ...current, note: value } : current))
        }
        open={Boolean(pendingExecution)}
        title="确认执行 Agent 建议"
      />
    </section>
  )
}

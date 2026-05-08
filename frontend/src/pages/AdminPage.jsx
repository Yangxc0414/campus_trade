import { useDeferredValue, useEffect, useEffectEvent, useRef, useState } from 'react'
import { Link } from 'react-router-dom'
import { request, requestBlob } from '../api/client'
import ActionModal from '../components/ActionModal'
import FeedbackNotice from '../components/FeedbackNotice'
import OracleRetrievalPanel from '../components/OracleRetrievalPanel'
import {
  isArchivedAdminOrder,
  isArchivedAdminProduct,
  isArchivedAdminReport,
  isArchivedAdminUser,
  isArchivedHotProduct,
  isArchivedUserTradeItem,
  splitArchivedRecords,
} from '../lib/demoRecords'
import {
  auditActionLabel,
  businessAuditActionLabel,
  compactDecisionId,
  confidenceLabel,
  formatDate,
  formatPrice,
  formatRatingCount,
  formatRatingValue,
  modelDisplayName,
  noticeTypeLabel,
  statusClass,
} from '../lib/format'

const tabs = [
  ['overview', '概览'],
  ['database', '数据库'],
  ['users', '用户'],
  ['products', '商品'],
  ['orders', '订单'],
  ['reports', '举报'],
  ['stats', '统计'],
  ['maintenance', '维护'],
]

const tabDescriptions = {
  overview: {
    title: '平台运行总览',
    description: '先看平台总体运行状态，再决定是去处理用户、商品、订单、举报还是维护任务。',
    helper: '适合快速判断今天的重点工作方向。',
  },
  database: {
    title: 'Oracle 数据库工作台',
    description: '直接核对真实 Oracle 对象、表空间、权限和审计结果，确认业务真相源是否健康。',
    helper: '适合排查数据库对象、运行时验证和安全配置。',
  },
  users: {
    title: '用户管理工作区',
    description: '围绕注册时间、角色和交易信誉筛选用户，再从结果里做导出和角色调整。',
    helper: '适合处理账号结构和运营分层问题。',
  },
  products: {
    title: '商品审核与状态管理',
    description: '把待审核、在售、已售和下架商品放到同一条处理链里，便于管理员快速判断。',
    helper: '适合审核商品、核对价格和处理状态流转。',
  },
  orders: {
    title: '后台订单核对台',
    description: '集中查看订单状态、买家信息和商品明细，适合做异常订单复核和导出。',
    helper: '适合和订单中心、客服会话联动排查问题。',
  },
  reports: {
    title: '举报处理台',
    description: '先筛选未处理举报，再结合商品、卖家和 AI 建议给出最终处理结果。',
    helper: '适合优先清理待处理内容。',
  },
  stats: {
    title: '统计与导出面板',
    description: '把热门商品、用户交易和分类销售放到同一个统计视角里，方便运营复盘。',
    helper: '适合按时间范围导出本周或本月的数据。',
  },
  maintenance: {
    title: '维护与运营中心',
    description: '分类、批量导入和公告发布都集中在这里，适合完成日常后台维护动作。',
    helper: '适合处理目录治理、CSV 导入和公告发布。',
  },
}

const adminQuickLinks = [
  {
    to: '/orders',
    title: '订单中心',
    description: '跳去核对买卖订单、状态流转和异常定位。',
  },
  {
    to: '/support',
    title: '客服会话',
    description: '联动查看用户反馈、AI 回复和人工处理进度。',
  },
  {
    to: '/profile',
    title: '个人信息',
    description: '查看管理员账号资料、安全设置和最近登录情况。',
  },
]

const productStatuses = ['全部', '待审核', '在售', '已售', '下架', '已驳回']
const orderStatuses = ['全部', '待支付', '已支付', '已完成', '已取消']
const reportStatuses = ['全部', '待处理', '已处理', '已驳回']
const userRoles = ['全部', 'USER', 'ADMIN']
const HOT_PRODUCT_DISPLAY_LIMIT = 10
const sortDirections = [['desc', '降序'], ['asc', '升序']]
const userSortOptions = [['registerTime', '注册时间'], ['username', '用户名'], ['role', '角色'], ['rating', '卖家评分']]
const productSortOptions = [['createTime', '发布时间'], ['productName', '商品名称'], ['price', '价格'], ['sellerName', '卖家'], ['categoryName', '分类']]
const orderSortOptions = [['orderTime', '下单时间'], ['orderId', '订单编号'], ['buyerName', '买家'], ['totalPrice', '总价'], ['orderStatus', '状态']]
const reportSortOptions = [['reportTime', '举报时间'], ['productName', '商品名称'], ['reporterName', '举报人'], ['status', '状态']]

const emptyDialog = {
  open: false,
  action: '',
  targetId: null,
  note: '',
  title: '',
  description: '',
  confirmLabel: '确认',
  cancelLabel: '取消',
  noteLabel: '',
  notePlaceholder: '',
  tone: 'primary',
  extra: null,
}
const emptyNoticeForm = { title: '', content: '', noticeType: 'NOTICE', active: true, pinned: false }
const defaultUserFilter = { keyword: '', role: '全部', sortBy: 'registerTime', sortDir: 'desc', startTime: '', endTime: '' }
const defaultProductFilter = { keyword: '', status: '全部', categoryId: 'all', sortBy: 'createTime', sortDir: 'desc', startTime: '', endTime: '' }
const defaultOrderFilter = { keyword: '', status: '全部', sortBy: 'orderTime', sortDir: 'desc', startTime: '', endTime: '' }
const defaultReportFilter = { keyword: '', status: '待处理', sortBy: 'reportTime', sortDir: 'desc', startTime: '', endTime: '' }
const defaultStatsFilter = { startTime: '', endTime: '' }

function buildQuery(entries) {
  const params = new URLSearchParams()
  entries.forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '' && value !== '全部' && value !== 'all') {
      params.set(key, value)
    }
  })
  const query = params.toString()
  return query ? `?${query}` : ''
}

function buildTimeRangeEntries(filter) {
  return [
    ['startTime', filter.startTime],
    ['endTime', filter.endTime],
  ]
}

function resolveOptionLabel(options, value, fallback) {
  return options.find(([optionValue]) => optionValue === value)?.[1] || fallback
}

function formatRangeSummary(label, startTime, endTime) {
  if (!startTime && !endTime) {
    return `${label}不限`
  }
  return `${label}：${startTime || '不限'} 至 ${endTime || '不限'}`
}

function ScopeSummaryStrip({ items }) {
  const visibleItems = items.filter(Boolean)
  if (!visibleItems.length) {
    return null
  }

  return (
    <div className="summary-strip admin-scope-strip">
      {visibleItems.map((item) => (
        <span key={item}>{item}</span>
      ))}
    </div>
  )
}

function downloadBlob(blob, fileName) {
  const url = URL.createObjectURL(blob)
  const anchor = document.createElement('a')
  anchor.href = url
  anchor.download = fileName || 'export.csv'
  document.body.append(anchor)
  anchor.click()
  anchor.remove()
  URL.revokeObjectURL(url)
}

function downloadTextFile(fileName, content) {
  downloadBlob(new Blob([content], { type: 'text/csv;charset=utf-8' }), fileName)
}

function ImportResultPanel({ result, title }) {
  if (!result) return null
  const hasFailures = result.failureCount > 0
  return (
    <div className={`panel inset maintenance-card maintenance-result-card ${hasFailures ? 'has-warning' : 'is-clean'}`}>
      <div className="maintenance-card-head">
        <div>
          <p className="eyebrow">导入反馈</p>
          <h3>{title}</h3>
          <p className="maintenance-card-copy">
            {hasFailures ? '本次导入已完成，但存在失败记录，建议根据下方提示修正后重新提交。' : '本次导入已完成，当前批次已成功处理。'}
          </p>
        </div>
        <span className={`maintenance-result-pill ${hasFailures ? 'warning' : 'success'}`}>
          {hasFailures ? '需复核' : '导入成功'}
        </span>
      </div>
      <div className="summary-strip maintenance-summary-strip">
        <span>总行数 {result.totalRows}</span>
        <span>成功 {result.successCount}</span>
        <span>失败 {result.failureCount}</span>
      </div>
      {result.messages?.length > 0 ? (
        <div className="message-list maintenance-message-list">
          {result.messages.map((message, index) => <p key={`${title}-${index}`}>{message}</p>)}
        </div>
      ) : (
        <div className="empty-note">本次导入没有额外提示。</div>
      )}
    </div>
  )
}

function OracleStatusPill({ ok, label }) {
  return <span className={`summary-pill oracle-status-pill ${ok ? 'success' : 'danger'}`}>{label}</span>
}

function OracleObjectList({ items, title }) {
  return (
    <div className="panel inset oracle-object-card">
      <div className="section-header">
        <h3>{title}</h3>
        <span className="summary-pill">{items.length}</span>
      </div>
      {items.length > 0 ? (
        <div className="oracle-code-list">
          {items.map((item) => (
            <code className="oracle-code-pill" key={`${title}-${item}`}>
              {item}
            </code>
          ))}
        </div>
      ) : (
        <div className="empty-note">暂无数据</div>
      )}
    </div>
  )
}

function OracleGrantList({ grants }) {
  return (
    <div className="panel inset oracle-object-card">
      <div className="section-header">
        <h3>最小权限授权矩阵</h3>
        <span className="summary-pill">{grants.length}</span>
      </div>
      {grants.length > 0 ? (
        <div className="oracle-grant-list">
          {grants.map((grant) => (
            <div className="oracle-grant-row" key={`${grant.grantee}-${grant.objectName}-${grant.privilege}`}>
              <strong>{grant.grantee}</strong>
              <span>{grant.objectName}</span>
              <code>{grant.privilege}</code>
            </div>
          ))}
        </div>
      ) : (
        <div className="empty-note">暂无授权信息</div>
      )}
    </div>
  )
}

function OracleAuditList({ logs }) {
  return (
    <div className="oracle-audit-list">
      {logs.map((log) => (
        <article className="oracle-audit-row" key={log.auditId}>
          <div className="oracle-audit-head">
            <strong>{log.entityType} #{log.entityKey}</strong>
            <span className="summary-pill">{businessAuditActionLabel(log.actionType)}</span>
          </div>
          <div className="oracle-audit-meta">
            <span>数据库用户：{log.dbUserName}</span>
            <span>客户端标识：{log.clientIdentifier || '未设置'}</span>
            <span>模块：{log.moduleName || 'JDBC Thin Client'}</span>
            <span>时间：{formatDate(log.changedAt)}</span>
          </div>
          {log.remark && <p>{log.remark}</p>}
          <div className="oracle-audit-payloads">
            <div>
              <small>变更前</small>
              <pre>{log.oldDataPreview || '无'}</pre>
            </div>
            <div>
              <small>变更后</small>
              <pre>{log.newDataPreview || '无'}</pre>
            </div>
          </div>
        </article>
      ))}
    </div>
  )
}

function OracleSnapshotPreview({ rows }) {
  return (
    <div className="oracle-snapshot-list">
      {rows.map((row) => (
        <div className="oracle-snapshot-row" key={row.userId}>
          <strong>{row.username}</strong>
          <span>总交易额 {formatPrice(row.totalTradeAmount)}</span>
          <span>买家订单 {row.buyerOrderCount}</span>
          <span>完成订单 {row.completedOrderCount}</span>
          <span>卖家相关订单 {row.sellerOrderCount}</span>
          <span>发布商品 {row.publishedProductCount}</span>
        </div>
      ))}
    </div>
  )
}

function auditRecommendationLabel(action) {
  return auditActionLabel(action)
}

function auditDecisionStatusLabel(status) {
  switch (status) {
    case 'EXECUTED':
      return '已执行'
    case 'BLOCKED':
      return '已阻止'
    case 'FAILED':
      return '执行失败'
    case 'PROPOSED':
      return '待确认'
    default:
      return '已生成建议'
  }
}

function canApplyAuditSuggestion(suggestion) {
  return Boolean(suggestion?.decisionId && suggestion?.canApplyDirectly && suggestion?.decisionStatus === 'PROPOSED')
}

function auditSuggestionHint(suggestion) {
  if (suggestion?.decisionStatus === 'EXECUTED') {
    return '这条 AI 决策已经执行，结果已写入业务数据与审计链路。'
  }
  if (suggestion?.decisionStatus === 'BLOCKED') {
    return '这条 AI 决策曾被阻止执行，请先完成人工复核后再决定最终处理。'
  }
  if (suggestion?.decisionStatus === 'FAILED') {
    return '这条 AI 决策执行失败，请检查业务状态后重试，或改为人工处理。'
  }
  if (suggestion?.canApplyDirectly) {
    return '这条建议可直接进入确认执行，提交时会携带决策编号写入完整审计链路。'
  }
  return '这条建议仅作辅助判断，当前不能直接执行，请结合缺失信息人工复核。'
}

function buildAuditApplyLabel(suggestion) {
  if (!suggestion) {
    return '按 AI 建议执行'
  }
  switch (suggestion.recommendedAction) {
    case 'APPROVE':
      return '按 AI 建议通过'
    case 'REJECT':
      return '按 AI 建议驳回'
    case 'APPROVE_REPORT':
      return '按 AI 建议判定成立'
    case 'REJECT_REPORT':
      return '按 AI 建议驳回举报'
    default:
      return '需要人工复核'
  }
}

function AuditSuggestionCard({ suggestion, applyLabel, onApply }) {
  if (!suggestion) {
    return null
  }

  return (
    <div className="publish-ai-card admin-ai-card">
      <div className="publish-ai-meta">
        <span>{auditRecommendationLabel(suggestion.recommendedAction)}</span>
        <span>{auditDecisionStatusLabel(suggestion.decisionStatus)}</span>
        <span>{suggestion.canApplyDirectly ? '可直接执行' : '需人工复核'}</span>
        <span>{modelDisplayName(suggestion.model)}</span>
        <span>{confidenceLabel(suggestion.confidence)}</span>
        <span>{compactDecisionId(suggestion.decisionId)}</span>
      </div>

      <div className="publish-ai-block">
        <strong>建议摘要</strong>
        <p>{suggestion.summary}</p>
      </div>

      <div className="publish-ai-block">
        <strong>建议说明</strong>
        <p>{suggestion.suggestedNote}</p>
      </div>

      <div className="publish-ai-block">
        <strong>执行提示</strong>
        <p>{auditSuggestionHint(suggestion)}</p>
      </div>

      {(suggestion.resultStatus || suggestion.executedAt || suggestion.appliedAction) && (
        <div className="publish-ai-block">
          <strong>最近执行结果</strong>
          <p>
            {[
              suggestion.appliedAction ? `执行动作：${auditRecommendationLabel(suggestion.appliedAction)}` : null,
              suggestion.resultStatus ? `结果状态：${suggestion.resultStatus}` : null,
              suggestion.executedAt ? `执行时间：${formatDate(suggestion.executedAt)}` : null,
            ].filter(Boolean).join(' ｜ ')}
          </p>
        </div>
      )}

      {suggestion.decisionReasons?.length > 0 && (
        <div className="publish-ai-list">
          <span className="publish-ai-label">判断依据</span>
          <ul>
            {suggestion.decisionReasons.map((item) => (
              <li key={`${suggestion.entityType}-reason-${item}`}>{item}</li>
            ))}
          </ul>
        </div>
      )}

      {suggestion.riskFlags?.length > 0 && (
        <div className="publish-ai-list">
          <span className="publish-ai-label">风险提醒</span>
          <ul>
            {suggestion.riskFlags.map((item) => (
              <li key={`${suggestion.entityType}-risk-${item}`}>{item}</li>
            ))}
          </ul>
        </div>
      )}

      {suggestion.missingInformation?.length > 0 && (
        <div className="publish-ai-list">
          <span className="publish-ai-label">仍需补充</span>
          <ul>
            {suggestion.missingInformation.map((item) => (
              <li key={`${suggestion.entityType}-missing-${item}`}>{item}</li>
            ))}
          </ul>
        </div>
      )}

      {typeof onApply === 'function' && (
        <div className="admin-ai-actions">
          <button className="primary-btn" onClick={onApply} type="button">
            {applyLabel}
          </button>
        </div>
      )}
    </div>
  )
}

function InsightListBlock({ title, items, tone = 'default' }) {
  if (!items?.length) {
    return null
  }

  return (
    <section className={`ops-ai-section ${tone === 'default' ? '' : `is-${tone}`}`.trim()}>
      <div className="ops-ai-section-head">
        <strong>{title}</strong>
        <span className="summary-pill">{items.length}</span>
      </div>
      <ul className="ops-ai-list">
        {items.map((item) => (
          <li key={`${title}-${item}`}>{item}</li>
        ))}
      </ul>
    </section>
  )
}

function SellerActionTargetSection({ items, title, tone = 'default', onOpenDetail, onOpenProducts, onOpenReports }) {
  if (!items?.length) {
    return null
  }

  return (
    <section className={`ops-ai-section seller-action-section ${tone === 'default' ? '' : `is-${tone}`}`.trim()}>
      <div className="ops-ai-section-head">
        <strong>{title}</strong>
        <span className="summary-pill">{items.length}</span>
      </div>
      <div className="seller-action-grid">
        {items.map((item) => (
          <article className="seller-action-card" key={`${title}-${item.userId}`}>
            <div className="seller-action-head">
              <strong>{item.username}</strong>
              <span className="summary-pill">{item.profileLevel}</span>
            </div>
            <div className="seller-action-meta">
              <span>信誉分 {item.trustScore}</span>
              <span>订单 {item.sellerOrderCount}</span>
              <span>发布 {item.publishedProductCount}</span>
              <span>成立举报 {item.approvedReportedProductCount}</span>
            </div>
            <div className="seller-action-buttons">
              <button className="ghost-btn" onClick={() => onOpenDetail(item)} type="button">卖家详情</button>
              <button className="ghost-btn" onClick={() => onOpenProducts(item)} type="button">最近商品</button>
              <button className="ghost-btn" onClick={() => onOpenReports(item)} type="button">举报记录</button>
            </div>
          </article>
        ))}
      </div>
    </section>
  )
}

function ProductInsightPanel({ insight, question, loading, onQuestionChange, onGenerate }) {
  return (
    <div className="panel inset ops-ai-panel">
      <div className="ops-ai-hero">
        <div className="ops-ai-copy">
          <p className="eyebrow">AI 运营分析</p>
          <h3>商品冷热总结</h3>
          <p className="maintenance-card-copy">
            只使用后台受控统计数据生成分析，包括热销排行、分类销量、在售库存和上架时长，不直接给 AI 数据库权限。
          </p>
        </div>
        <div className="maintenance-chip-row">
          <span className="summary-pill">受控数据输入</span>
          <span className="summary-pill">人工判断执行</span>
          {insight?.model && <span className="summary-pill">{modelDisplayName(insight.model)}</span>}
        </div>
      </div>

      <label className="ops-ai-prompt">
        想重点看什么
        <textarea
          name="productInsightQuestion"
          onChange={(event) => onQuestionChange(event.target.value)}
          placeholder="例如：哪些商品卖得最火，哪些库存积压明显，后台下一步该先处理什么？"
          rows="3"
          value={question}
        />
      </label>

      <div className="ops-ai-toolbar">
        <button className="primary-btn" disabled={loading} onClick={onGenerate} type="button">
          {loading ? '分析生成中...' : '生成 AI 商品分析'}
        </button>
        <p className="helper-text">默认会同时总结热销商品、滞销商品、分类走势和可人工跟进的运营动作。</p>
      </div>

      {insight ? (
        <div className="ops-ai-output">
          <div className="ops-ai-summary-card">
            <div className="ops-ai-summary-main">
              <p className="eyebrow">AI 总结</p>
              <h4>{insight.summary}</h4>
              <p>{insight.marketPulse}</p>
            </div>
            <div className="ops-ai-meta">
              <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
              <span className="summary-pill">{formatDate(insight.generatedAt)}</span>
            </div>
          </div>

          <div className="ops-ai-grid">
            <InsightListBlock items={insight.hotSignals} title="热销信号" tone="hot" />
            <InsightListBlock items={insight.slowSignals} title="滞销信号" tone="slow" />
            <InsightListBlock items={insight.categorySignals} title="分类走势" tone="category" />
            <InsightListBlock items={insight.actionSuggestions} title="建议动作" tone="action" />
          </div>

          {insight.riskFlags?.length > 0 && (
            <div className="ops-ai-risk">
              <div className="ops-ai-section-head">
                <strong>使用提醒</strong>
                <span className="summary-pill">{insight.riskFlags.length}</span>
              </div>
              <ul className="ops-ai-list">
                {insight.riskFlags.map((item) => (
                  <li key={`risk-${item}`}>{item}</li>
                ))}
              </ul>
            </div>
          )}

          <p className="helper-text ops-ai-footnote">{insight.dataScope}</p>
        </div>
      ) : (
        <div className="empty-note">
          还没有生成 AI 分析。点击上方按钮后，管理员可以快速看到哪些商品卖得快、哪些在积压，以及更适合人工跟进的方向。
        </div>
      )}
    </div>
  )
}

function SellerInsightPanel({ insight, filter, question, loading, onQuestionChange, onGenerate, onOpenDetail, onOpenProducts, onOpenReports }) {
  const activeScope = [
    filter.keyword.trim() ? `关键词 ${filter.keyword.trim()}` : '当前关键词不限',
    filter.role === '全部' ? '角色默认聚焦普通用户卖家' : `角色 ${filter.role}`,
    filter.startTime || filter.endTime
      ? `注册区间 ${filter.startTime || '不限'} 至 ${filter.endTime || '不限'}`
      : '注册时间不限',
  ]

  return (
    <div className="panel inset ops-ai-panel seller-ai-panel">
      <div className="ops-ai-hero">
        <div className="ops-ai-copy">
          <p className="eyebrow">AI 卖家画像分析</p>
          <h3>当前筛选卖家画像总结</h3>
          <p className="maintenance-card-copy">
            基于当前用户筛选结果里的普通用户卖家画像快照做总结，重点看高信誉卖家、需重点关注卖家和样本仍偏少的新卖家。
          </p>
        </div>
        <div className="maintenance-chip-row">
          <span className="summary-pill">受控画像输入</span>
          <span className="summary-pill">不改信誉分</span>
          <span className="summary-pill">仅人工跟进</span>
          {insight?.model && <span className="summary-pill">{modelDisplayName(insight.model)}</span>}
        </div>
      </div>

      <div className="maintenance-chip-row">
        {activeScope.map((item) => (
          <span className="summary-pill" key={item}>{item}</span>
        ))}
      </div>

      <label className="ops-ai-prompt">
        想重点看什么
        <textarea
          name="sellerInsightQuestion"
          onChange={(event) => onQuestionChange(event.target.value)}
          placeholder="例如：当前筛选出来的卖家里，哪些更稳定，哪些需要优先人工复核？"
          rows="3"
          value={question}
        />
      </label>

      <div className="ops-ai-toolbar">
        <button className="primary-btn" disabled={loading} onClick={onGenerate} type="button">
          {loading ? '分析生成中...' : '生成 AI 卖家画像分析'}
        </button>
        <p className="helper-text">分析只会读取当前筛选结果中的受控卖家画像快照，不会自动修改角色、信誉等级或账号状态。</p>
      </div>

      {insight ? (
        <div className="ops-ai-output">
          <div className="ops-ai-summary-card">
            <div className="ops-ai-summary-main">
              <p className="eyebrow">AI 总结</p>
              <h4>{insight.summary}</h4>
              <p>{insight.reputationPulse}</p>
            </div>
            <div className="ops-ai-meta">
              <span className="summary-pill">{confidenceLabel(insight.confidence)}</span>
              <span className="summary-pill">{formatDate(insight.generatedAt)}</span>
            </div>
          </div>

          <div className="ops-ai-mini-metrics">
            <div className="ops-ai-mini-metric">
              <span>匹配用户</span>
              <strong>{insight.matchedUserCount}</strong>
              <small>当前筛选结果总数</small>
            </div>
            <div className="ops-ai-mini-metric">
              <span>纳入分析卖家</span>
              <strong>{insight.analyzedSellerCount}</strong>
              <small>有发布、订单或评价信号</small>
            </div>
            <div className="ops-ai-mini-metric">
              <span>高信誉卖家</span>
              <strong>{insight.highTrustSellerCount}</strong>
              <small>更适合作为正向样本</small>
            </div>
            <div className="ops-ai-mini-metric">
              <span>需重点关注</span>
              <strong>{insight.riskSellerCount}</strong>
              <small>建议优先人工复核</small>
            </div>
            <div className="ops-ai-mini-metric">
              <span>样本偏少</span>
              <strong>{insight.sampleLimitedSellerCount}</strong>
              <small>画像仍在形成中</small>
            </div>
          </div>

          <div className="ops-ai-grid">
            <InsightListBlock items={insight.strongSignals} title="高信誉与稳定信号" tone="trust" />
            <InsightListBlock items={insight.riskSignals} title="需重点关注信号" tone="slow" />
            <InsightListBlock items={insight.sampleSignals} title="样本不足卖家" tone="sample" />
            <InsightListBlock items={insight.actionSuggestions} title="建议动作" tone="action" />
          </div>

          {(insight.strongSellerTargets?.length > 0 || insight.riskSellerTargets?.length > 0 || insight.sampleSellerTargets?.length > 0) && (
            <div className="ops-ai-output">
              <div className="ops-ai-section-head">
                <strong>联动处理入口</strong>
                <span className="summary-pill">从总结直接进入后台动作</span>
              </div>
              <div className="seller-action-layout">
                <SellerActionTargetSection
                  items={insight.riskSellerTargets}
                  onOpenDetail={onOpenDetail}
                  onOpenProducts={onOpenProducts}
                  onOpenReports={onOpenReports}
                  title="优先复核卖家"
                  tone="slow"
                />
                <SellerActionTargetSection
                  items={insight.strongSellerTargets}
                  onOpenDetail={onOpenDetail}
                  onOpenProducts={onOpenProducts}
                  onOpenReports={onOpenReports}
                  title="高信誉卖家"
                  tone="trust"
                />
                <SellerActionTargetSection
                  items={insight.sampleSellerTargets}
                  onOpenDetail={onOpenDetail}
                  onOpenProducts={onOpenProducts}
                  onOpenReports={onOpenReports}
                  title="样本仍少卖家"
                  tone="sample"
                />
              </div>
            </div>
          )}

          {insight.riskFlags?.length > 0 && (
            <div className="ops-ai-risk">
              <div className="ops-ai-section-head">
                <strong>使用提醒</strong>
                <span className="summary-pill">{insight.riskFlags.length}</span>
              </div>
              <ul className="ops-ai-list">
                {insight.riskFlags.map((item) => (
                  <li key={`seller-risk-${item}`}>{item}</li>
                ))}
              </ul>
            </div>
          )}

          <p className="helper-text ops-ai-footnote">{insight.dataScope}</p>
        </div>
      ) : (
        <div className="empty-note">
          还没有生成 AI 卖家画像总结。先按用户页条件筛选，再点击上方按钮，管理员就能看到这批卖家里谁更稳定、谁更需要人工跟进。
        </div>
      )}
    </div>
  )
}

export default function AdminPage() {
  const usersWorkspaceRef = useRef(null)
  const productsWorkspaceRef = useRef(null)
  const reportsWorkspaceRef = useRef(null)
  const [activeTab, setActiveTab] = useState('overview')
  const [dashboard, setDashboard] = useState(null)
  const [databaseStatus, setDatabaseStatus] = useState(null)
  const [users, setUsers] = useState([])
  const [products, setProducts] = useState([])
  const [orders, setOrders] = useState([])
  const [reports, setReports] = useState([])
  const [hotProducts, setHotProducts] = useState([])
  const [userTrade, setUserTrade] = useState([])
  const [categorySales, setCategorySales] = useState([])
  const [categories, setCategories] = useState([])
  const [notices, setNotices] = useState([])
  const [userTradeSummaries, setUserTradeSummaries] = useState({})
  const [categoryName, setCategoryName] = useState('')
  const [editingCategoryId, setEditingCategoryId] = useState(null)
  const [editingCategoryName, setEditingCategoryName] = useState('')
  const [noticeForm, setNoticeForm] = useState(emptyNoticeForm)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [baseLoading, setBaseLoading] = useState(true)
  const [databaseLoading, setDatabaseLoading] = useState(false)
  const [tableLoading, setTableLoading] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)
  const [actionLoading, setActionLoading] = useState('')
  const [productAuditSuggestions, setProductAuditSuggestions] = useState({})
  const [reportAuditSuggestions, setReportAuditSuggestions] = useState({})
  const [productInsight, setProductInsight] = useState(null)
  const [productInsightQuestion, setProductInsightQuestion] = useState('')
  const [sellerInsight, setSellerInsight] = useState(null)
  const [sellerInsightQuestion, setSellerInsightQuestion] = useState('')
  const [oracleInsight, setOracleInsight] = useState(null)
  const [oracleInsightQuestion, setOracleInsightQuestion] = useState('')
  const [oracleInsightNotice, setOracleInsightNotice] = useState({ type: '', text: '' })
  const [sellerWorkbenchFocus, setSellerWorkbenchFocus] = useState(null)
  const [dialog, setDialog] = useState(emptyDialog)
  const [categoryImportFile, setCategoryImportFile] = useState(null)
  const [productImportFile, setProductImportFile] = useState(null)
  const [categoryImportResult, setCategoryImportResult] = useState(null)
  const [productImportResult, setProductImportResult] = useState(null)
  const [showArchivedRecords, setShowArchivedRecords] = useState(false)
  const [showAllHotProducts, setShowAllHotProducts] = useState(false)

  const [userFilter, setUserFilter] = useState(defaultUserFilter)
  const [productFilter, setProductFilter] = useState(defaultProductFilter)
  const [orderFilter, setOrderFilter] = useState(defaultOrderFilter)
  const [reportFilter, setReportFilter] = useState(defaultReportFilter)
  const [statsFilter, setStatsFilter] = useState(defaultStatsFilter)

  const deferredUserKeyword = useDeferredValue(userFilter.keyword)
  const deferredProductKeyword = useDeferredValue(productFilter.keyword)
  const deferredOrderKeyword = useDeferredValue(orderFilter.keyword)
  const deferredReportKeyword = useDeferredValue(reportFilter.keyword)
  const userQuery = buildQuery([['keyword', deferredUserKeyword.trim()], ['role', userFilter.role], ['sortBy', userFilter.sortBy], ['sortDir', userFilter.sortDir], ...buildTimeRangeEntries(userFilter)])
  const productQuery = buildQuery([['keyword', deferredProductKeyword.trim()], ['status', productFilter.status], ['categoryId', productFilter.categoryId], ['sortBy', productFilter.sortBy], ['sortDir', productFilter.sortDir], ...buildTimeRangeEntries(productFilter)])
  const orderQuery = buildQuery([['keyword', deferredOrderKeyword.trim()], ['status', orderFilter.status], ['sortBy', orderFilter.sortBy], ['sortDir', orderFilter.sortDir], ...buildTimeRangeEntries(orderFilter)])
  const reportQuery = buildQuery([['keyword', deferredReportKeyword.trim()], ['status', reportFilter.status], ['sortBy', reportFilter.sortBy], ['sortDir', reportFilter.sortDir], ...buildTimeRangeEntries(reportFilter)])
  const statsQuery = buildQuery(buildTimeRangeEntries(statsFilter))
  const userSortLabel = resolveOptionLabel(userSortOptions, userFilter.sortBy, '注册时间')
  const productSortLabel = resolveOptionLabel(productSortOptions, productFilter.sortBy, '发布时间')
  const orderSortLabel = resolveOptionLabel(orderSortOptions, orderFilter.sortBy, '下单时间')
  const reportSortLabel = resolveOptionLabel(reportSortOptions, reportFilter.sortBy, '举报时间')
  const sortDirectionLabel = (sortDir) => resolveOptionLabel(sortDirections, sortDir, '降序')
  const selectedProductCategoryName = productFilter.categoryId === 'all'
    ? '全部分类'
    : categories.find((category) => String(category.categoryId) === String(productFilter.categoryId))?.categoryName || '全部分类'
  const { visible: visibleUsers, archived: archivedUsers } = splitArchivedRecords(users, isArchivedAdminUser)
  const { visible: visibleProducts, archived: archivedProducts } = splitArchivedRecords(products, isArchivedAdminProduct)
  const { visible: visibleOrders, archived: archivedOrders } = splitArchivedRecords(orders, isArchivedAdminOrder)
  const { visible: visibleReports, archived: archivedReports } = splitArchivedRecords(reports, isArchivedAdminReport)
  const { visible: visibleHotProducts, archived: archivedHotProducts } = splitArchivedRecords(hotProducts, isArchivedHotProduct)
  const { visible: visibleUserTrade, archived: archivedUserTrade } = splitArchivedRecords(userTrade, isArchivedUserTradeItem)
  const displayedUsers = showArchivedRecords ? users : visibleUsers
  const displayedProducts = showArchivedRecords ? products : visibleProducts
  const displayedOrders = showArchivedRecords ? orders : visibleOrders
  const displayedReports = showArchivedRecords ? reports : visibleReports
  const hotProductPool = showArchivedRecords ? hotProducts : visibleHotProducts
  const displayedHotProducts = showAllHotProducts ? hotProductPool : hotProductPool.slice(0, HOT_PRODUCT_DISPLAY_LIMIT)
  const hiddenHotProductCount = Math.max(hotProductPool.length - displayedHotProducts.length, 0)
  const displayedUserTrade = showArchivedRecords ? userTrade : visibleUserTrade
  const archivedRecordCountByTab = {
    overview: archivedHotProducts.length + archivedUserTrade.length,
    users: archivedUsers.length,
    products: archivedProducts.length,
    orders: archivedOrders.length,
    reports: archivedReports.length,
    stats: archivedHotProducts.length + archivedUserTrade.length,
  }
  const activeArchivedRecordCount = archivedRecordCountByTab[activeTab] ?? 0

  const reload = () => setReloadKey((current) => current + 1)
  const resetUserFilter = () => setUserFilter(defaultUserFilter)
  const resetProductFilter = () => setProductFilter(defaultProductFilter)
  const resetOrderFilter = () => setOrderFilter(defaultOrderFilter)
  const resetReportFilter = () => setReportFilter(defaultReportFilter)
  const resetStatsFilter = () => setStatsFilter(defaultStatsFilter)
  const focusAdminTab = (nextTab) => {
    setActiveTab(nextTab)
    window.requestAnimationFrame(() => {
      window.scrollTo({ top: 0, behavior: 'smooth' })
    })
  }
  const mergeProductAuditSuggestion = (productId, patch) => {
    setProductAuditSuggestions((current) => {
      const previous = current[productId]
      if (!previous) {
        return current
      }
      const nextPatch = typeof patch === 'function' ? patch(previous) : patch
      return {
        ...current,
        [productId]: {
          ...previous,
          ...nextPatch,
        },
      }
    })
  }
  const mergeReportAuditSuggestion = (reportId, patch) => {
    setReportAuditSuggestions((current) => {
      const previous = current[reportId]
      if (!previous) {
        return current
      }
      const nextPatch = typeof patch === 'function' ? patch(previous) : patch
      return {
        ...current,
        [reportId]: {
          ...previous,
          ...nextPatch,
        },
      }
    })
  }
  const openDialog = (config) => setDialog({ ...emptyDialog, open: true, ...config })
  const closeDialog = () => setDialog(emptyDialog)

  const generateProductAuditSuggestion = async (productId) => {
    setActionLoading(`ai-product-${productId}`)
    try {
      const suggestion = await request('/ai/audit-assistant/product', {
        method: 'POST',
        body: { productId },
      })
      setProductAuditSuggestions((current) => ({ ...current, [productId]: suggestion }))
      setFeedback({
        type: 'success',
        text: suggestion.canApplyDirectly
          ? '商品审核建议已生成，可直接进入确认执行。'
          : '商品审核建议已生成，但当前需要人工复核，不能直接执行。',
      })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const generateReportAuditSuggestion = async (reportId) => {
    setActionLoading(`ai-report-${reportId}`)
    try {
      const suggestion = await request('/ai/audit-assistant/report', {
        method: 'POST',
        body: { reportId },
      })
      setReportAuditSuggestions((current) => ({ ...current, [reportId]: suggestion }))
      setFeedback({
        type: 'success',
        text: suggestion.canApplyDirectly
          ? '举报处理建议已生成，可直接进入确认执行。'
          : '举报处理建议已生成，但当前需要人工复核，不能直接执行。',
      })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const generateProductInsight = async () => {
    setActionLoading('ai-product-insight')
    try {
      const insight = await request('/ai/product-insight-assistant/summary', {
        method: 'POST',
        body: {
          focusQuestion: productInsightQuestion.trim() || undefined,
        },
        timeoutMs: 60000,
      })
      setProductInsight(insight)
      setFeedback({ type: 'success', text: '商品冷热分析已生成，可结合排行结果继续人工判断。' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const generateSellerInsight = async () => {
    setActionLoading('ai-seller-insight')
    try {
      const insight = await request('/ai/seller-insight-assistant/summary', {
        method: 'POST',
        body: {
          focusQuestion: sellerInsightQuestion.trim() || undefined,
          keyword: userFilter.keyword.trim() || undefined,
          role: userFilter.role === '全部' ? undefined : userFilter.role,
          sortBy: userFilter.sortBy || undefined,
          sortDir: userFilter.sortDir || undefined,
          startTime: userFilter.startTime || undefined,
          endTime: userFilter.endTime || undefined,
        },
        timeoutMs: 60000,
      })
      setSellerInsight(insight)
      setFeedback({ type: 'success', text: '卖家画像分析已生成，可结合下方用户结果继续人工复核。' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const generateOracleInsight = async (options = {}) => {
    const nextQuestion = typeof options.question === 'string' ? options.question : oracleInsightQuestion
    if (typeof options.question === 'string') {
      setOracleInsightQuestion(options.question)
    }

    setActionLoading('ai-oracle-insight')
    setOracleInsightNotice({ type: 'info', text: '正在通过受控工具读取 Oracle 快照，请稍等...' })
    try {
      const insight = await request('/ai/oracle-insight-assistant/query', {
        method: 'POST',
        body: {
          question: nextQuestion.trim() || undefined,
          scope: options.scope || undefined,
          startTime: statsFilter.startTime || undefined,
          endTime: statsFilter.endTime || undefined,
        },
        timeoutMs: 60000,
      })
      setOracleInsight(insight)
      setOracleInsightNotice({ type: 'success', text: 'Oracle 检索总结已生成，已展示受控工具轨迹和数据来源。' })
      setFeedback({ type: 'success', text: 'Oracle 检索总结已生成，下面可以直接展示工具轨迹和数据来源。' })
    } catch (error) {
      setOracleInsightNotice({ type: 'danger', text: error.message })
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const loadBaseData = useEffectEvent(async () => {
    setBaseLoading(true)
    try {
      const [dashboardData, hotData, userTradeData, categorySalesData, categoryData, noticeData] = await Promise.all([
        request('/admin/dashboard'),
        request('/admin/stats/hot-products'),
        request('/admin/stats/user-trade'),
        request('/admin/stats/category-sales'),
        request('/categories'),
        request('/admin/notices'),
      ])
      setDashboard(dashboardData)
      setHotProducts(hotData)
      setUserTrade(userTradeData)
      setCategorySales(categorySalesData)
      setCategories(categoryData)
      setNotices(noticeData)
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setBaseLoading(false)
    }
  })

  const loadUsers = useEffectEvent(async () => {
    setTableLoading(true)
    try {
      setUsers(await request(`/admin/users${userQuery}`))
    } catch (error) {
      setUsers([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setTableLoading(false)
    }
  })

  const loadProducts = useEffectEvent(async () => {
    setTableLoading(true)
    try {
      const data = await request(`/admin/products${productQuery}`)
      setProducts(data)
      setProductAuditSuggestions((current) =>
        Object.fromEntries(data.map((item) => [item.productId, current[item.productId]]).filter(([, value]) => value)),
      )
    } catch (error) {
      setProducts([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setTableLoading(false)
    }
  })

  const loadOrders = useEffectEvent(async () => {
    setTableLoading(true)
    try {
      setOrders(await request(`/admin/orders${orderQuery}`))
    } catch (error) {
      setOrders([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setTableLoading(false)
    }
  })

  const loadReports = useEffectEvent(async () => {
    setTableLoading(true)
    try {
      const data = await request(`/admin/reports${reportQuery}`)
      setReports(data)
      setReportAuditSuggestions((current) =>
        Object.fromEntries(data.map((item) => [item.reportId, current[item.reportId]]).filter(([, value]) => value)),
      )
    } catch (error) {
      setReports([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setTableLoading(false)
    }
  })

  const loadDatabaseStatus = async () => {
    setDatabaseLoading(true)
    try {
      setDatabaseStatus(await request('/admin/database/oracle-features'))
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setDatabaseLoading(false)
    }
  }

  const refreshTradeSnapshot = async () => {
    setActionLoading('refresh-trade-snapshot')
    try {
      await request('/admin/database/refresh-trade-snapshot', { method: 'POST' })
      await loadDatabaseStatus()
      setFeedback({ type: 'success', text: 'Oracle 交易快照已刷新' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  useEffect(() => { loadBaseData() }, [reloadKey])
  useEffect(() => { if (activeTab === 'database') loadDatabaseStatus() }, [activeTab, reloadKey])
  useEffect(() => { if (activeTab === 'users') loadUsers() }, [activeTab, reloadKey, userQuery])
  useEffect(() => { if (activeTab === 'products') loadProducts() }, [activeTab, reloadKey, productQuery])
  useEffect(() => { if (activeTab === 'orders') loadOrders() }, [activeTab, reloadKey, orderQuery])
  useEffect(() => { if (activeTab === 'reports') loadReports() }, [activeTab, reloadKey, reportQuery])
  useEffect(() => { setSellerInsight(null) }, [userQuery])
  useEffect(() => {
    if (!feedback.text) {
      return undefined
    }
    const timeoutId = window.setTimeout(() => {
      setFeedback({ type: '', text: '' })
    }, 4500)
    return () => window.clearTimeout(timeoutId)
  }, [feedback])
  useEffect(() => {
    if (!sellerWorkbenchFocus || sellerWorkbenchFocus.tab !== activeTab) {
      return undefined
    }

    const refs = {
      users: usersWorkspaceRef,
      products: productsWorkspaceRef,
      reports: reportsWorkspaceRef,
    }
    const targetRef = refs[sellerWorkbenchFocus.tab]
    const handle = window.requestAnimationFrame(() => {
      targetRef?.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
    })
    return () => window.cancelAnimationFrame(handle)
  }, [activeTab, sellerWorkbenchFocus, users, products, reports])

  const baseReady = !baseLoading && dashboard

  const updateRole = async (userId, role) => {
    setActionLoading(`role-${userId}`)
    try {
      await request(`/admin/users/${userId}/role`, { method: 'PUT', body: { role } })
      setFeedback({ type: 'success', text: '用户角色已更新' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const loadTradeSummary = async (userId) => {
    setActionLoading(`summary-${userId}`)
    try {
      const summary = await request(`/admin/users/${userId}/trade-summary`)
      setUserTradeSummaries((current) => ({ ...current, [userId]: summary }))
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const saveCategory = async (event) => {
    event.preventDefault()
    if (!categoryName.trim()) return setFeedback({ type: 'danger', text: '请输入分类名称' })
    setActionLoading('category-create')
    try {
      await request('/categories', { method: 'POST', body: { categoryName: categoryName.trim() } })
      setCategoryName('')
      setFeedback({ type: 'success', text: '分类已创建' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const saveCategoryEdit = async (categoryId) => {
    if (!editingCategoryName.trim()) return setFeedback({ type: 'danger', text: '分类名称不能为空' })
    setActionLoading(`category-edit-${categoryId}`)
    try {
      await request(`/categories/${categoryId}`, { method: 'PUT', body: { categoryName: editingCategoryName.trim() } })
      setEditingCategoryId(null)
      setEditingCategoryName('')
      setFeedback({ type: 'success', text: '分类已更新' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const saveNotice = async (event) => {
    event.preventDefault()
    if (!noticeForm.title.trim() || !noticeForm.content.trim()) return setFeedback({ type: 'danger', text: '请完整填写公告标题和内容' })
    setActionLoading('notice-create')
    try {
      await request('/admin/notices', { method: 'POST', body: { ...noticeForm, title: noticeForm.title.trim(), content: noticeForm.content.trim() } })
      setNoticeForm(emptyNoticeForm)
      setFeedback({ type: 'success', text: '公告已发布' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const buildNoticePayload = (notice, overrides = {}) => ({
    title: notice.title,
    content: notice.content,
    noticeType: notice.noticeType,
    active: notice.noticeStatus === 'ACTIVE',
    pinned: notice.pinned,
    ...overrides,
  })

  const toggleNoticePinned = async (notice) => {
    setActionLoading(`notice-pin-${notice.noticeId}`)
    try {
      await request(`/admin/notices/${notice.noticeId}`, {
        method: 'PUT',
        body: buildNoticePayload(notice, { pinned: !notice.pinned }),
      })
      setFeedback({ type: 'success', text: notice.pinned ? '\u516c\u544a\u5df2\u53d6\u6d88\u7f6e\u9876' : '\u516c\u544a\u5df2\u7f6e\u9876' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const openSellerDetail = async (target) => {
    setActiveTab('users')
    setUserFilter((current) => ({ ...current, keyword: target.username, role: 'USER', sortBy: 'rating', sortDir: 'desc' }))
    setSellerWorkbenchFocus({ tab: 'users', userId: target.userId, username: target.username })
    await loadTradeSummary(target.userId)
    setFeedback({ type: 'success', text: `已定位到卖家 ${target.username}，并加载交易概览。` })
  }

  const openSellerProducts = (target) => {
    setActiveTab('products')
    setProductFilter((current) => ({
      ...current,
      keyword: target.username,
      status: '全部',
      categoryId: 'all',
      startTime: '',
      endTime: '',
      sortBy: 'createTime',
      sortDir: 'desc',
    }))
    setSellerWorkbenchFocus({ tab: 'products', userId: target.userId, username: target.username })
    setFeedback({ type: 'success', text: `已切换到 ${target.username} 的最近商品记录。` })
  }

  const openSellerReports = (target) => {
    setActiveTab('reports')
    setReportFilter((current) => ({
      ...current,
      keyword: target.username,
      status: '全部',
      startTime: '',
      endTime: '',
      sortBy: 'reportTime',
      sortDir: 'desc',
    }))
    setSellerWorkbenchFocus({ tab: 'reports', userId: target.userId, username: target.username })
    setFeedback({ type: 'success', text: `已切换到 ${target.username} 的举报记录。` })
  }

  const toggleNoticeActive = async (notice) => {
    setActionLoading(`notice-status-${notice.noticeId}`)
    try {
      await request(`/admin/notices/${notice.noticeId}`, {
        method: 'PUT',
        body: buildNoticePayload(notice, { active: notice.noticeStatus !== 'ACTIVE' }),
      })
      setFeedback({ type: 'success', text: notice.noticeStatus === 'ACTIVE' ? '\u516c\u544a\u5df2\u53d6\u6d88\u751f\u6548' : '\u516c\u544a\u5df2\u8bbe\u4e3a\u751f\u6548' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const handleDialogConfirm = async () => {
    const requiresNote = ['audit', 'product-status', 'report', 'apply-product-decision', 'apply-report-decision'].includes(dialog.action)
    if (requiresNote && !dialog.note.trim()) return setFeedback({ type: 'danger', text: '请填写处理说明' })
    setActionLoading(dialog.action || 'dialog')
    try {
      let successText = '操作已完成'
      if (dialog.action === 'audit') {
        await request(`/products/${dialog.targetId}/audit`, { method: 'PUT', body: { approved: dialog.extra.approved, auditComment: dialog.note.trim() } })
        successText = '商品审核已完成'
      }
      if (dialog.action === 'product-status') {
        await request(`/admin/products/${dialog.targetId}/status`, { method: 'PUT', body: { status: dialog.extra.status, auditComment: dialog.note.trim() } })
        successText = '商品状态已更新'
      }
      if (dialog.action === 'report') {
        await request(`/admin/reports/${dialog.targetId}/process`, { method: 'PUT', body: { approved: dialog.extra.approved, note: dialog.note.trim() } })
        successText = '举报处理已完成'
      }
      if (dialog.action === 'apply-product-decision') {
        const execution = await request(`/ai/audit-assistant/product/decisions/${dialog.extra.decisionId}/apply`, {
          method: 'POST',
          body: {
            confirmedAction: dialog.extra.confirmedAction,
            finalNote: dialog.note.trim(),
          },
        })
        mergeProductAuditSuggestion(dialog.targetId, {
          decisionStatus: execution.executionStatus,
          resultStatus: execution.resultStatus,
          appliedAction: execution.appliedAction,
          appliedNote: execution.appliedNote,
          executedAt: execution.executedAt,
        })
        successText = '已按 AI 决策执行商品审核，结果已写入业务表与审计日志'
      }
      if (dialog.action === 'apply-report-decision') {
        const execution = await request(`/ai/audit-assistant/report/decisions/${dialog.extra.decisionId}/apply`, {
          method: 'POST',
          body: {
            confirmedAction: dialog.extra.confirmedAction,
            finalNote: dialog.note.trim(),
          },
        })
        mergeReportAuditSuggestion(dialog.targetId, {
          decisionStatus: execution.executionStatus,
          resultStatus: execution.resultStatus,
          appliedAction: execution.appliedAction,
          appliedNote: execution.appliedNote,
          executedAt: execution.executedAt,
        })
        successText = '已按 AI 决策执行举报处理，结果已写入业务表与审计日志'
      }
      if (dialog.action === 'delete-product') {
        await request(`/admin/products/${dialog.targetId}`, { method: 'DELETE' })
        successText = '商品已删除'
      }
      if (dialog.action === 'delete-category') {
        await request(`/categories/${dialog.targetId}`, { method: 'DELETE' })
        successText = '分类已删除'
      }
      if (dialog.action === 'delete-notice') {
        await request(`/admin/notices/${dialog.targetId}`, { method: 'DELETE' })
        successText = '公告已删除'
      }
      setFeedback({ type: 'success', text: successText })
      closeDialog()
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const applyProductAuditSuggestion = (productId) => {
    const suggestion = productAuditSuggestions[productId]
    if (!suggestion) {
      return
    }
    if (!canApplyAuditSuggestion(suggestion)) {
      setFeedback({ type: 'danger', text: '这条 AI 建议当前不能直接执行，请先人工复核。' })
      return
    }
    if (suggestion.recommendedAction === 'APPROVE') {
      openDialog({
        action: 'apply-product-decision',
        targetId: productId,
        note: suggestion.suggestedNote || '审核通过',
        title: '按 AI 决策通过商品审核',
        description: `确认后会使用当前 ${compactDecisionId(suggestion.decisionId)} 执行商品审核，并把执行结果写入数据库审计链路。`,
        confirmLabel: '确认通过',
        noteLabel: '最终处理说明',
        notePlaceholder: '请输入最终处理说明',
        extra: { decisionId: suggestion.decisionId, confirmedAction: suggestion.recommendedAction },
      })
      return
    }
    if (suggestion.recommendedAction === 'REJECT') {
      openDialog({
        action: 'apply-product-decision',
        targetId: productId,
        note: suggestion.suggestedNote || '审核未通过',
        title: '按 AI 决策驳回商品',
        description: `确认后会使用当前 ${compactDecisionId(suggestion.decisionId)} 执行商品驳回，并把执行结果写入数据库审计链路。`,
        confirmLabel: '确认驳回',
        noteLabel: '最终处理说明',
        notePlaceholder: '请输入最终处理说明',
        tone: 'danger',
        extra: { decisionId: suggestion.decisionId, confirmedAction: suggestion.recommendedAction },
      })
    }
  }

  const applyReportAuditSuggestion = (reportId) => {
    const suggestion = reportAuditSuggestions[reportId]
    if (!suggestion) {
      return
    }
    if (!canApplyAuditSuggestion(suggestion)) {
      setFeedback({ type: 'danger', text: '这条 AI 建议当前不能直接执行，请先人工复核。' })
      return
    }
    if (suggestion.recommendedAction === 'APPROVE_REPORT') {
      openDialog({
        action: 'apply-report-decision',
        targetId: reportId,
        note: suggestion.suggestedNote || '举报成立',
        title: '按 AI 决策判定举报成立',
        description: `确认后会使用当前 ${compactDecisionId(suggestion.decisionId)} 执行举报成立处理，并把执行结果写入数据库审计链路。`,
        confirmLabel: '确认成立',
        noteLabel: '最终处理说明',
        notePlaceholder: '请输入最终处理说明',
        tone: 'danger',
        extra: { decisionId: suggestion.decisionId, confirmedAction: suggestion.recommendedAction },
      })
      return
    }
    if (suggestion.recommendedAction === 'REJECT_REPORT') {
      openDialog({
        action: 'apply-report-decision',
        targetId: reportId,
        note: suggestion.suggestedNote || '举报不成立',
        title: '按 AI 决策驳回举报',
        description: `确认后会使用当前 ${compactDecisionId(suggestion.decisionId)} 执行举报驳回，并把执行结果写入数据库审计链路。`,
        confirmLabel: '确认驳回',
        noteLabel: '最终处理说明',
        notePlaceholder: '请输入最终处理说明',
        extra: { decisionId: suggestion.decisionId, confirmedAction: suggestion.recommendedAction },
      })
    }
  }

  const exportCurrentData = async (type) => {
    setActionLoading(`export-${type}`)
    try {
      let path = `/admin/export/stats${statsQuery}`
      if (type === 'users') path = `/admin/export/users${userQuery}`
      if (type === 'products') path = `/admin/export/products${productQuery}`
      if (type === 'orders') path = `/admin/export/orders${orderQuery}`
      if (type === 'reports') path = `/admin/export/reports${reportQuery}`
      const { blob, fileName } = await requestBlob(path)
      downloadBlob(blob, fileName || `${type}.csv`)
      setFeedback({ type: 'success', text: '导出完成，文件已开始下载' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const importCsv = async (type) => {
    const file = type === 'categories' ? categoryImportFile : productImportFile
    if (!file) return setFeedback({ type: 'danger', text: '请先选择要导入的 CSV 文件' })
    setActionLoading(`import-${type}`)
    try {
      const formData = new FormData()
      formData.append('file', file)
      const result = await request(`/admin/import/${type}`, { method: 'POST', body: formData, formData: true })
      if (type === 'categories') setCategoryImportResult(result)
      if (type === 'products') setProductImportResult(result)
      setFeedback({ type: 'success', text: '导入任务已完成' })
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const downloadTemplate = (type) => {
    if (type === 'categories') {
      downloadTextFile('categories_template.csv', '\uFEFFcategoryName\n教材\n电子产品\n生活用品\n')
      return
    }
    downloadTextFile('products_template.csv', '\uFEFFproductName,description,price,listingType,categoryName,sellerUsername,status,auditComment,createTime\n高等数学教材,九成新含笔记,28,SALE,教材资料,张同学,在售,批量导入,2026-03-17 10:00:00\n')
  }

  const activeTabLabel = tabs.find(([key]) => key === activeTab)?.[1] || '概览'
  const activeNoticeCount = notices.filter((notice) => notice.noticeStatus === 'ACTIVE').length
  const pinnedNoticeCount = notices.filter((notice) => notice.pinned).length
  const latestCategoryImportLabel = categoryImportResult ? `${categoryImportResult.successCount}/${categoryImportResult.totalRows}` : '未执行'
  const latestProductImportLabel = productImportResult ? `${productImportResult.successCount}/${productImportResult.totalRows}` : '未执行'
  const activeTabMeta = tabDescriptions[activeTab] || tabDescriptions.overview
  const workspaceSnapshot = baseReady ? [
    ['注册用户', dashboard.userCount, '当前平台累计账号数'],
    ['待审商品', dashboard.pendingProductCount, '适合优先处理审核积压'],
    ['待处理举报', dashboard.pendingReportCount, '适合优先清理风险内容'],
    ['平台交易额', formatPrice(dashboard.totalTradeAmount), '用于观察整体成交走势'],
  ] : []
  const overviewHotProducts = displayedHotProducts.slice(0, 8)
  const overviewUserTrade = displayedUserTrade.slice(0, 8)
  const overviewActionCards = baseReady ? [
    ['待审商品', dashboard.pendingProductCount, '商品模块', '先处理还没审核的发布内容。', 'products'],
    ['待处理举报', dashboard.pendingReportCount, '举报模块', '优先清理高风险和待确认内容。', 'reports'],
    ['热销分析', hotProductPool.length, '统计模块', '快速查看热销与滞销的运营信号。', 'stats'],
    ['公告维护', activeNoticeCount, '维护模块', '继续管理生效公告、导入和目录。', 'maintenance'],
  ] : []
  const databaseCounts = databaseStatus ? [
    [databaseStatus.counts.tableCount, '数据表'],
    [databaseStatus.counts.primaryKeyCount, '主键'],
    [databaseStatus.counts.foreignKeyCount, '外键'],
    [databaseStatus.counts.indexCount, '索引'],
    [databaseStatus.counts.viewCount, '视图'],
    [databaseStatus.counts.sequenceCount, '序列'],
    [databaseStatus.counts.triggerCount, '触发器'],
    [databaseStatus.counts.procedureCount, '过程'],
    [databaseStatus.counts.functionCount, '函数'],
    [databaseStatus.counts.lobCount, 'LOB'],
    [databaseStatus.counts.materializedViewCount, '物化视图'],
    [databaseStatus.counts.schedulerJobCount, '调度任务'],
    [databaseStatus.counts.securityUserCount, '数据库用户'],
    [databaseStatus.counts.securityRoleCount, '角色'],
    [databaseStatus.counts.auditLogCount, '审计日志'],
  ] : []
  const renderExportButton = (type, label = '导出当前结果 CSV') => (
    <button
      className="ghost-btn"
      disabled={actionLoading === `export-${type}`}
      onClick={() => exportCurrentData(type)}
      type="button"
    >
      {actionLoading === `export-${type}` ? '导出中...' : label}
    </button>
  )

  return (
    <section className="page-stack">
      <section className="admin-shell">
        <aside className="panel admin-sidebar print-hidden">
          <div className="admin-sidebar-head">
            <p className="eyebrow">管理后台</p>
            <h2>模块导航</h2>
            <p className="panel-copy">左侧切换模块，右侧专注做筛选、导出和处理动作，更符合后台工作台的使用习惯。</p>
          </div>

          <div className="admin-sidebar-nav">
            {tabs.map(([key, label]) => (
              <button
                className={activeTab === key ? 'admin-nav-button active' : 'admin-nav-button'}
                key={key}
                onClick={() => focusAdminTab(key)}
                type="button"
              >
                <span>{label}</span>
                <small>{tabDescriptions[key]?.helper || '进入模块'}</small>
              </button>
            ))}
          </div>

          {baseReady && (
            <div className="admin-sidebar-summary">
              <span className="summary-pill">用户 {dashboard.userCount}</span>
              <span className="summary-pill">商品 {dashboard.productCount}</span>
              <span className="summary-pill">订单 {dashboard.orderCount}</span>
              <span className="summary-pill">待审 {dashboard.pendingProductCount}</span>
            </div>
          )}
        </aside>

        <section className="panel admin-main">
          <div className="admin-workbench-hero">
            <div className="admin-workbench-copy">
              <div>
                <p className="eyebrow">管理后台</p>
                <h1>{activeTabMeta.title}</h1>
                <p className="panel-copy">{activeTabMeta.description}</p>
              </div>

              <div className="summary-strip">
                <span>当前模块：{activeTabLabel}</span>
                <span>分类 {categories.length}</span>
                <span>公告 {notices.length}</span>
                {baseReady && <span>订单 {dashboard.orderCount}</span>}
              </div>

              {activeArchivedRecordCount > 0 && (
                <div className="action-row print-hidden">
                  <span className="summary-pill">
                    {showArchivedRecords ? `已展开 ${activeArchivedRecordCount} 条归档联调记录` : `默认已折叠 ${activeArchivedRecordCount} 条归档联调记录`}
                  </span>
                  <button className="ghost-btn" onClick={() => setShowArchivedRecords((current) => !current)} type="button">
                    {showArchivedRecords ? '隐藏归档记录' : `显示归档记录（${activeArchivedRecordCount}）`}
                  </button>
                </div>
              )}
            </div>

            <div className="admin-workbench-side">
              {baseReady && (
                <div className="admin-workbench-metrics">
                  {workspaceSnapshot.map(([label, value, hint]) => (
                    <div className="stat-card admin-workbench-stat" key={label}>
                      <span>{label}</span>
                      <strong>{value}</strong>
                      <small>{hint}</small>
                    </div>
                  ))}
                </div>
              )}

              <div className="ops-shortcut-grid admin-shortcut-grid print-hidden">
                {adminQuickLinks.map((item) => (
                  <Link className="ops-shortcut-card admin-shortcut-card" key={item.to} to={item.to}>
                    <strong>{item.title}</strong>
                    <p>{item.description}</p>
                  </Link>
                ))}
              </div>
            </div>
          </div>

          <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

          {baseLoading && <div className="loading-state">后台数据加载中...</div>}

        {baseReady && ['overview', 'stats'].includes(activeTab) && (
          <div className="panel inset print-hidden">
            <div className="admin-section-head">
              <div>
                <h3>统计时间范围</h3>
                <p>导出统计数据时会使用这里的时间范围，方便确认“导出的就是当前筛选条件”。</p>
              </div>
              <div className="admin-local-toolbar">
                <button className="ghost-btn" onClick={resetStatsFilter} type="button">
                  清空时间
                </button>
                {renderExportButton('stats')}
                <button className="ghost-btn" onClick={() => window.print()} type="button">
                  打印当前视图
                </button>
              </div>
            </div>
            <div className="filter-toolbar filter-toolbar-admin">
              <label>统计开始时间<input name="statsStartTime" onChange={(event) => setStatsFilter((current) => ({ ...current, startTime: event.target.value }))} placeholder="选择统计开始日期和时间" title="选择统计开始日期和时间" type="datetime-local" value={statsFilter.startTime} /></label>
              <label>统计结束时间<input name="statsEndTime" onChange={(event) => setStatsFilter((current) => ({ ...current, endTime: event.target.value }))} placeholder="选择统计结束日期和时间" title="选择统计结束日期和时间" type="datetime-local" value={statsFilter.endTime} /></label>
            </div>
            <ScopeSummaryStrip items={[formatRangeSummary('统计时间', statsFilter.startTime, statsFilter.endTime)]} />
            <p className="helper-text">这里的时间范围仅用于统计导出，不会改变页面上的实时概览与排行展示。</p>
          </div>
        )}

        {baseReady && activeTab === 'overview' && (
          <div className="page-stack">
            <div className="stats-grid">
              {[
                [dashboard.userCount, '注册用户'],
                [dashboard.productCount, '商品总数'],
                [dashboard.pendingProductCount, '待审核商品'],
                [dashboard.orderCount, '订单总数'],
                [dashboard.pendingReportCount, '待处理举报'],
                [formatPrice(dashboard.totalTradeAmount), '平台交易额'],
              ].map(([value, label]) => (
                <div className="stat-card" key={label}>
                  <strong>{value}</strong>
                  <span>{label}</span>
                </div>
              ))}
            </div>

            <div className="admin-overview-actions">
              {overviewActionCards.map(([label, value, target, description, tabKey]) => (
                <button className="admin-overview-action" key={label} onClick={() => focusAdminTab(tabKey)} type="button">
                  <small>{target}</small>
                  <strong>{label}</strong>
                  <span>{value}</span>
                  <p>{description}</p>
                </button>
              ))}
            </div>

            <div className="stats-columns">
              <div className="panel inset">
                <h3>热门商品排行</h3>
                {overviewHotProducts.length > 0
                  ? overviewHotProducts.map((item) => <div className="rank-row" key={`hot-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)
                  : <div className="empty-note">{archivedHotProducts.length > 0 && !showArchivedRecords ? '当前仅剩归档联调商品，点击“显示归档记录”后可继续查看历史样例。' : '当前没有可展示的热门商品。'}</div>}
                {displayedHotProducts.length > overviewHotProducts.length && (
                  <div className="admin-overview-ranking-footer">
                    <button className="ghost-btn block" onClick={() => focusAdminTab('stats')} type="button">
                      去统计页查看完整热门排行
                    </button>
                  </div>
                )}
              </div>
              <div className="panel inset">
                <h3>用户交易排行</h3>
                {overviewUserTrade.length > 0
                  ? overviewUserTrade.map((item) => <div className="rank-row" key={`trade-${item.id}`}><span>{item.name}</span><strong>{formatPrice(item.amount)}</strong></div>)
                  : <div className="empty-note">{archivedUserTrade.length > 0 && !showArchivedRecords ? '当前仅剩归档联调账号的交易排行，点击“显示归档记录”后可继续查看历史样例。' : '当前没有可展示的用户交易排行。'}</div>}
                {displayedUserTrade.length > overviewUserTrade.length && (
                  <div className="admin-overview-ranking-footer">
                    <button className="ghost-btn block" onClick={() => focusAdminTab('stats')} type="button">
                      去统计页查看完整交易排行
                    </button>
                  </div>
                )}
              </div>
              <div className="panel inset">
                <h3>分类销售统计</h3>
                {categorySales.map((item) => <div className="rank-row" key={`category-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'database' && (
          <div className="page-stack">
            <OracleRetrievalPanel
              insight={oracleInsight}
              loading={actionLoading === 'ai-oracle-insight'}
              notice={oracleInsightNotice}
              onCloseNotice={() => setOracleInsightNotice({ type: '', text: '' })}
              onGenerate={generateOracleInsight}
              onGenerateShortcut={(shortcut) => generateOracleInsight(shortcut)}
              onQuestionChange={setOracleInsightQuestion}
              question={oracleInsightQuestion}
            />

            <div className="panel inset">
              <div className="admin-section-head">
                <div>
                  <h3>持久化 Oracle 特性检查</h3>
                  <p>这里直接展示后端读取到的 Oracle 元数据与运行时结果，用于确认当前系统使用的是数据库真实对象，而不是代码内的模拟数据。</p>
                </div>
                <div className="admin-local-toolbar">
                  <button className="ghost-btn" disabled={databaseLoading} onClick={loadDatabaseStatus} type="button">
                    {databaseLoading ? '刷新中...' : '刷新 Oracle 状态'}
                  </button>
                  <button
                    className="primary-btn"
                    disabled={actionLoading === 'refresh-trade-snapshot'}
                    onClick={refreshTradeSnapshot}
                    type="button"
                  >
                    {actionLoading === 'refresh-trade-snapshot' ? '刷新快照中...' : '刷新交易快照'}
                  </button>
                </div>
              </div>

              {databaseLoading && !databaseStatus ? (
                <div className="loading-state">Oracle 特性检查中...</div>
              ) : databaseStatus ? (
                <div className="page-stack">
                  <div className="summary-strip">
                    <OracleStatusPill ok={databaseStatus.connectionUser.nonSystemUser} label={`当前用户 ${databaseStatus.connectionUser.currentSchemaUser}`} />
                    <OracleStatusPill ok={databaseStatus.connectionUser.matchesExpected} label={databaseStatus.connectionUser.matchesExpected ? '应用 Schema 匹配' : '应用 Schema 不匹配'} />
                    <OracleStatusPill ok={databaseStatus.tablespaces.defaultMatchesExpected} label={databaseStatus.tablespaces.defaultMatchesExpected ? '默认表空间匹配' : '默认表空间异常'} />
                    <OracleStatusPill ok={databaseStatus.tablespaces.indexMatchesExpected} label={databaseStatus.tablespaces.indexMatchesExpected ? '索引表空间匹配' : '索引表空间异常'} />
                    <OracleStatusPill ok={databaseStatus.tablespaces.lobMatchesExpected} label={databaseStatus.tablespaces.lobMatchesExpected ? 'LOB 表空间匹配' : 'LOB 表空间异常'} />
                  </div>

                  <div className="oracle-meta-grid">
                    <div className="oracle-meta-card">
                      <span>当前 Schema 用户</span>
                      <strong>{databaseStatus.connectionUser.currentSchemaUser || '-'}</strong>
                      <small>预期用户：{databaseStatus.connectionUser.expectedSchemaUser || '-'}</small>
                    </div>
                    <div className="oracle-meta-card">
                      <span>默认表空间</span>
                      <strong>{databaseStatus.tablespaces.defaultTablespace || '-'}</strong>
                      <small>预期：{databaseStatus.tablespaces.expectedDefaultTablespace || '-'}</small>
                    </div>
                    <div className="oracle-meta-card">
                      <span>索引 / LOB 表空间</span>
                      <strong>{databaseStatus.tablespaces.indexTablespaces.join(', ') || '-'}</strong>
                      <small>LOB：{databaseStatus.tablespaces.lobTablespaces.join(', ') || '-'}</small>
                    </div>
                  </div>

                  <div className="stats-grid">
                    {databaseCounts.map(([value, label]) => (
                      <div className="stat-card" key={label}>
                        <strong>{value}</strong>
                        <span>{label}</span>
                      </div>
                    ))}
                  </div>
                </div>
              ) : (
                <div className="empty-state">暂未加载 Oracle 特性状态</div>
              )}
            </div>

            {databaseStatus && (
              <>
                <div className="oracle-runtime-grid">
                  <div className="panel inset oracle-object-card">
                    <h3>视图运行时验证</h3>
                    <div className="summary-strip compact-summary-strip">
                      <span>HOT_PRODUCTS</span>
                      <span>返回 {databaseStatus.runtimeUsage.hotProductViewRowCount} 行</span>
                    </div>
                    <p className="helper-text">这个结果来自 Oracle 视图查询，用于后台热门商品排行。</p>
                  </div>

                  <div className="panel inset oracle-object-card">
                    <h3>函数运行时验证</h3>
                    <div className="summary-strip compact-summary-strip">
                      <span>FN_PRODUCT_AVAILABLE_QTY</span>
                      <span>Product #{databaseStatus.runtimeUsage.sampleProductId ?? '-'}</span>
                    </div>
                    <p className="helper-text">可售库存：{databaseStatus.runtimeUsage.sampleProductAvailableQuantity ?? '-'}。商品详情页展示的可售数量由这个 Oracle 函数返回。</p>
                  </div>

                  <div className="panel inset oracle-object-card">
                    <h3>过程运行时验证</h3>
                    <div className="summary-strip compact-summary-strip">
                      <span>USER_TOTAL_TRADE</span>
                      <span>User #{databaseStatus.runtimeUsage.sampleUserId ?? '-'}</span>
                    </div>
                    <p className="helper-text">返回总交易额：{databaseStatus.runtimeUsage.sampleUserTotalTradeAmount == null ? '-' : formatPrice(databaseStatus.runtimeUsage.sampleUserTotalTradeAmount)}。后台用户交易摘要直接依赖这个 Oracle 过程。</p>
                  </div>

                  <div className="panel inset oracle-object-card">
                    <h3>物化视图运行时验证</h3>
                    <div className="summary-strip compact-summary-strip">
                      <span>MV_USER_TRADE_SNAPSHOT</span>
                      <span>缓存 {databaseStatus.runtimeUsage.tradeSnapshotRowCount} 行</span>
                    </div>
                    <p className="helper-text">用户交易排行已切换为读取 Oracle 物化视图快照，并由调度任务定时刷新。</p>
                  </div>
                </div>

                <div className="oracle-object-grid">
                  <OracleObjectList items={databaseStatus.tables} title="数据表" />
                  <OracleObjectList items={databaseStatus.primaryKeys} title="主键" />
                  <OracleObjectList items={databaseStatus.foreignKeys} title="外键" />
                  <OracleObjectList items={databaseStatus.indexes} title="索引" />
                  <OracleObjectList items={databaseStatus.views} title="视图" />
                  <OracleObjectList items={databaseStatus.sequences} title="序列" />
                  <OracleObjectList items={databaseStatus.triggers} title="触发器" />
                  <OracleObjectList items={databaseStatus.procedures} title="过程" />
                  <OracleObjectList items={databaseStatus.functions} title="函数" />
                </div>

                <div className="panel inset">
                  <div className="section-header">
                    <h3>LOB 列与表空间</h3>
                    <span className="summary-pill">{databaseStatus.lobs.length}</span>
                  </div>
                  {databaseStatus.lobs.length > 0 ? (
                    <div className="oracle-lob-list">
                      {databaseStatus.lobs.map((lob) => (
                        <div className="oracle-lob-row" key={`${lob.tableName}-${lob.columnName}`}>
                          <strong>{lob.tableName}.{lob.columnName}</strong>
                          <span>{lob.dataType}</span>
                          <small>{lob.tablespaceName}</small>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="empty-note">暂未找到 LOB 列</div>
                  )}
                </div>

                <div className="oracle-object-grid">
                  <OracleObjectList items={databaseStatus.securityLayer.databaseUsers} title="数据库用户" />
                  <OracleObjectList items={databaseStatus.securityLayer.roles} title="Oracle 角色" />
                  <OracleGrantList grants={databaseStatus.securityLayer.grants} />
                  <div className="panel inset oracle-object-card">
                    <div className="section-header">
                      <h3>调度与快照对象</h3>
                      <span className="summary-pill">{databaseStatus.schedulerSnapshot.materializedViews.length + databaseStatus.schedulerSnapshot.schedulerJobs.length}</span>
                    </div>
                    <div className="oracle-grant-list">
                      {databaseStatus.schedulerSnapshot.materializedViews.map((view) => (
                        <div className="oracle-grant-row" key={view.viewName}>
                          <strong>{view.viewName}</strong>
                          <span>{view.refreshMethod} / {view.refreshMode}</span>
                          <code>{view.staleness}</code>
                        </div>
                      ))}
                      {databaseStatus.schedulerSnapshot.schedulerJobs.map((job) => (
                        <div className="oracle-grant-row" key={job.jobName}>
                          <strong>{job.jobName}</strong>
                          <span>{job.enabled ? '已启用' : '未启用'} · {job.state || '未知状态'}</span>
                          <code>{job.lastRunStatus || '未运行'}</code>
                        </div>
                      ))}
                    </div>
                  </div>
                </div>

                <div className="panel inset">
                  <div className="section-header">
                    <h3>物化视图快照预览</h3>
                    <span className="summary-pill">{databaseStatus.schedulerSnapshot.snapshotPreview.length}</span>
                  </div>
                  {databaseStatus.schedulerSnapshot.snapshotPreview.length > 0 ? (
                    <OracleSnapshotPreview rows={databaseStatus.schedulerSnapshot.snapshotPreview} />
                  ) : (
                    <div className="empty-note">暂无交易快照数据</div>
                  )}
                </div>

                <div className="panel inset">
                  <div className="section-header">
                    <h3>审计日志与 CLOB 留痕</h3>
                    <span className="summary-pill">{databaseStatus.auditFeature.totalLogCount}</span>
                  </div>
                  {databaseStatus.auditFeature.recentLogs.length > 0 ? (
                    <OracleAuditList logs={databaseStatus.auditFeature.recentLogs} />
                  ) : (
                    <div className="empty-note">当前还没有审计日志</div>
                  )}
                </div>
              </>
            )}
          </div>
        )}

        {activeTab === 'users' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="admin-section-head">
                <div>
                  <h3>用户筛选</h3>
                  <p>先筛选注册时间、角色和关键词，再从这里直接导出当前结果。</p>
                </div>
                <div className="admin-local-toolbar">
                  <button className="ghost-btn" onClick={resetUserFilter} type="button">清空筛选</button>
                  {renderExportButton('users')}
                </div>
              </div>
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input name="userKeyword" onChange={(event) => setUserFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="用户名 / 邮箱 / 手机号" value={userFilter.keyword} /></label>
                <label>用户角色<select name="userRoleFilter" onChange={(event) => setUserFilter((current) => ({ ...current, role: event.target.value }))} value={userFilter.role}>{userRoles.map((role) => <option key={role} value={role}>{role}</option>)}</select></label>
                <label>注册开始时间<input name="userStartTime" onChange={(event) => setUserFilter((current) => ({ ...current, startTime: event.target.value }))} placeholder="选择注册开始日期和时间" title="选择注册开始日期和时间" type="datetime-local" value={userFilter.startTime} /></label>
                <label>注册结束时间<input name="userEndTime" onChange={(event) => setUserFilter((current) => ({ ...current, endTime: event.target.value }))} placeholder="选择注册结束日期和时间" title="选择注册结束日期和时间" type="datetime-local" value={userFilter.endTime} /></label>
                <label>排序列<select name="userSortBy" onChange={(event) => setUserFilter((current) => ({ ...current, sortBy: event.target.value }))} value={userFilter.sortBy}>{userSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select name="userSortDir" onChange={(event) => setUserFilter((current) => ({ ...current, sortDir: event.target.value }))} value={userFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
              <ScopeSummaryStrip
                items={[
                  `当前结果 ${displayedUsers.length} 位用户`,
                  userFilter.role === '全部' ? '角色不限' : `角色 ${userFilter.role}`,
                  deferredUserKeyword.trim() ? `关键词 ${deferredUserKeyword.trim()}` : '关键词不限',
                  `排序 ${userSortLabel} · ${sortDirectionLabel(userFilter.sortDir)}`,
                  formatRangeSummary('注册时间', userFilter.startTime, userFilter.endTime),
                ]}
              />
            </div>

            <SellerInsightPanel
              filter={userFilter}
              insight={sellerInsight}
              loading={actionLoading === 'ai-seller-insight'}
              onGenerate={generateSellerInsight}
              onOpenDetail={openSellerDetail}
              onOpenProducts={openSellerProducts}
              onOpenReports={openSellerReports}
              onQuestionChange={setSellerInsightQuestion}
              question={sellerInsightQuestion}
            />

            {tableLoading ? <div className="loading-state">用户数据加载中...</div> : displayedUsers.length > 0 ? <div className="admin-table compact-admin-table" ref={usersWorkspaceRef}>
              <div className="admin-table-head admin-users-head print-hidden">
                <span>用户</span>
                <span>账户与时间</span>
                <span>交易概览</span>
                <span>操作</span>
              </div>
              {displayedUsers.map((item) => {
                const summary = userTradeSummaries[item.userId]
                const isFocusedSeller = sellerWorkbenchFocus?.tab === 'users' && sellerWorkbenchFocus?.userId === item.userId
                return <div className={`table-row admin-data-row admin-users-row ${isFocusedSeller ? 'is-focused-seller' : ''}`.trim()} key={item.userId}>
                  <div className="admin-cell">
                    <strong>{item.username}</strong>
                    <p>{item.email || '未填写邮箱'} / {item.phone || '未填写手机号'}</p>
                  </div>
                  <div className="admin-cell">
                    <small>角色 {item.role}</small>
                    <small>注册于 {formatDate(item.registerTime)}</small>
                    <small>卖家评分 {formatRatingValue(item.rating)} · {formatRatingCount(item.ratingCount)}</small>
                  </div>
                  <div className="admin-cell">
                    {summary ? <div className="summary-strip compact-summary-strip">
                      <span>交易总额 {formatPrice(summary.totalTradeAmount)}</span>
                      <span>购买订单 {summary.buyerOrderCount}</span>
                      <span>完成订单 {summary.completedOrderCount}</span>
                      <span>卖出相关订单 {summary.sellerOrderCount}</span>
                    </div> : <small>点击右侧“交易概览”加载摘要</small>}
                  </div>
                  <div className="row-actions print-hidden admin-action-stack">
                    <select disabled={actionLoading === `role-${item.userId}`} name={`userRole-${item.userId}`} onChange={(event) => updateRole(item.userId, event.target.value)} value={item.role}>
                      <option value="USER">USER</option>
                      <option value="ADMIN">ADMIN</option>
                    </select>
                    <button className="ghost-btn" disabled={actionLoading === `summary-${item.userId}`} onClick={() => loadTradeSummary(item.userId)} type="button">
                      {actionLoading === `summary-${item.userId}` ? '加载中...' : '交易概览'}
                    </button>
                  </div>
                </div>
              })}
            </div> : <div className="empty-note">{archivedUsers.length > 0 && !showArchivedRecords ? '当前仅剩归档账号，点击“显示归档记录”后可继续查看历史联调数据。' : '当前筛选下没有匹配用户。'}</div>}
          </div>
        )}

        {activeTab === 'products' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="admin-section-head">
                <div>
                  <h3>商品筛选</h3>
                  <p>商品筛选和导出放在同一区域，避免不确定导出的是不是刚刚筛过的结果。</p>
                </div>
                <div className="admin-local-toolbar">
                  <button className="ghost-btn" onClick={resetProductFilter} type="button">清空筛选</button>
                  {renderExportButton('products')}
                </div>
              </div>
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input name="productKeyword" onChange={(event) => setProductFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="商品名称或描述" value={productFilter.keyword} /></label>
                <label>分类<select name="productCategoryId" onChange={(event) => setProductFilter((current) => ({ ...current, categoryId: event.target.value }))} value={productFilter.categoryId}><option value="all">全部分类</option>{categories.map((category) => <option key={category.categoryId} value={category.categoryId}>{category.categoryName}</option>)}</select></label>
                <label>发布时间开始<input name="productStartTime" onChange={(event) => setProductFilter((current) => ({ ...current, startTime: event.target.value }))} placeholder="选择发布开始日期和时间" title="选择发布开始日期和时间" type="datetime-local" value={productFilter.startTime} /></label>
                <label>发布时间结束<input name="productEndTime" onChange={(event) => setProductFilter((current) => ({ ...current, endTime: event.target.value }))} placeholder="选择发布结束日期和时间" title="选择发布结束日期和时间" type="datetime-local" value={productFilter.endTime} /></label>
                <label>排序列<select name="productSortBy" onChange={(event) => setProductFilter((current) => ({ ...current, sortBy: event.target.value }))} value={productFilter.sortBy}>{productSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select name="productSortDir" onChange={(event) => setProductFilter((current) => ({ ...current, sortDir: event.target.value }))} value={productFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
              <div className="status-tabs">{productStatuses.map((item) => <button className={productFilter.status === item ? 'status-tab active' : 'status-tab'} key={item} onClick={() => setProductFilter((current) => ({ ...current, status: item }))} type="button">{item}</button>)}</div>
              <ScopeSummaryStrip
                items={[
                  `当前结果 ${displayedProducts.length} 件商品`,
                  productFilter.status === '全部' ? '状态不限' : `状态 ${productFilter.status}`,
                  `分类 ${selectedProductCategoryName}`,
                  deferredProductKeyword.trim() ? `关键词 ${deferredProductKeyword.trim()}` : '关键词不限',
                  `排序 ${productSortLabel} · ${sortDirectionLabel(productFilter.sortDir)}`,
                  formatRangeSummary('发布时间', productFilter.startTime, productFilter.endTime),
                ]}
              />
            </div>

            {tableLoading ? <div className="loading-state">商品数据加载中...</div> : displayedProducts.length > 0 ? <div className="admin-table compact-admin-table" ref={productsWorkspaceRef}>
              <div className="admin-table-head admin-products-head print-hidden">
                <span>商品</span>
                <span>卖家与分类</span>
                <span>状态与审核</span>
                <span>操作</span>
              </div>
              {displayedProducts.map((item) => <div className={`table-row admin-data-row admin-products-row ${sellerWorkbenchFocus?.tab === 'products' && sellerWorkbenchFocus?.username === item.sellerName ? 'is-focused-seller' : ''}`.trim()} key={item.productId}>
              <div className="admin-cell">
                <strong>{item.productName}</strong>
                <p>{item.description || '暂无描述'}</p>
              </div>
              <div className="admin-cell">
                <small>{item.sellerName}</small>
                <small>{item.categoryName}</small>
                <small>{formatPrice(item.price)} / {formatDate(item.createTime)}</small>
              </div>
              <div className="admin-cell">
                <div className="summary-strip compact-summary-strip">
                  <span className={`status-pill ${statusClass(item.status)}`}>{item.status}</span>
                  <span>审核说明：{item.auditComment || '暂无'}</span>
                </div>
              </div>
              <div className="row-actions print-hidden admin-action-stack">
                {item.status === '待审核' && <>
                  <button className="primary-btn" onClick={() => openDialog({ action: 'audit', targetId: item.productId, note: '审核通过', title: '确认通过审核', description: '审核通过后商品会进入公开在售状态。', confirmLabel: '确认通过', extra: { approved: true } })} type="button">通过</button>
                  <button className="ghost-btn" onClick={() => openDialog({ action: 'audit', targetId: item.productId, note: '审核未通过', title: '确认驳回商品', description: '驳回后商品不会出现在公开列表。', confirmLabel: '确认驳回', tone: 'danger', extra: { approved: false } })} type="button">驳回</button>
                </>}
                {['在售', '已售'].includes(item.status) && <button className="ghost-btn" onClick={() => openDialog({ action: 'product-status', targetId: item.productId, note: item.status === '已售' ? '管理员下架已售商品' : '管理员下架商品', title: '确认下架商品', description: item.status === '已售' ? '该商品已产生交易记录，下架后会保留历史数据并从公开列表中隐藏。' : '下架后商品会从公开列表中隐藏。', confirmLabel: '确认下架', tone: 'danger', extra: { status: '下架' } })} type="button">下架</button>}
                <button className="ghost-btn" onClick={() => openDialog({ action: 'delete-product', targetId: item.productId, title: '确认删除商品', description: '仅允许删除没有订单、聊天、举报和评价历史的商品；存在关联历史时会被系统拦截。', confirmLabel: '确认删除', tone: 'danger' })} type="button">删除</button>
                {item.status === '待审核' && (
                  <>
                    <button
                      className="ghost-btn"
                      disabled={actionLoading === `ai-product-${item.productId}`}
                      onClick={() => generateProductAuditSuggestion(item.productId)}
                      type="button"
                    >
                      {actionLoading === `ai-product-${item.productId}` ? '生成中...' : 'AI 审核建议'}
                    </button>
                    <AuditSuggestionCard
                      applyLabel={buildAuditApplyLabel(productAuditSuggestions[item.productId])}
                      onApply={
                        canApplyAuditSuggestion(productAuditSuggestions[item.productId])
                          ? () => applyProductAuditSuggestion(item.productId)
                          : null
                      }
                      suggestion={productAuditSuggestions[item.productId]}
                    />
                  </>
                )}
              </div>
            </div>)}</div> : <div className="empty-note">{archivedProducts.length > 0 && !showArchivedRecords ? '当前仅剩归档联调商品，点击“显示归档记录”后可继续查看历史样例。' : '当前筛选下没有匹配商品。'}</div>}
          </div>
        )}

        {activeTab === 'orders' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="admin-section-head">
                <div>
                  <h3>订单筛选</h3>
                  <p>按订单状态、下单时间和关键词筛选后，可直接导出当前订单结果。</p>
                </div>
                <div className="admin-local-toolbar">
                  <button className="ghost-btn" onClick={resetOrderFilter} type="button">清空筛选</button>
                  {renderExportButton('orders')}
                </div>
              </div>
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input name="orderKeyword" onChange={(event) => setOrderFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="订单号 / 买家 / 商品 / 卖家" value={orderFilter.keyword} /></label>
                <label>订单状态<select name="orderStatusFilter" onChange={(event) => setOrderFilter((current) => ({ ...current, status: event.target.value }))} value={orderFilter.status}>{orderStatuses.map((item) => <option key={item} value={item}>{item}</option>)}</select></label>
                <label>下单开始时间<input name="orderStartTime" onChange={(event) => setOrderFilter((current) => ({ ...current, startTime: event.target.value }))} placeholder="选择下单开始日期和时间" title="选择下单开始日期和时间" type="datetime-local" value={orderFilter.startTime} /></label>
                <label>下单结束时间<input name="orderEndTime" onChange={(event) => setOrderFilter((current) => ({ ...current, endTime: event.target.value }))} placeholder="选择下单结束日期和时间" title="选择下单结束日期和时间" type="datetime-local" value={orderFilter.endTime} /></label>
                <label>排序列<select name="orderSortBy" onChange={(event) => setOrderFilter((current) => ({ ...current, sortBy: event.target.value }))} value={orderFilter.sortBy}>{orderSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select name="orderSortDir" onChange={(event) => setOrderFilter((current) => ({ ...current, sortDir: event.target.value }))} value={orderFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
              <ScopeSummaryStrip
                items={[
                  `当前结果 ${displayedOrders.length} 笔订单`,
                  orderFilter.status === '全部' ? '状态不限' : `状态 ${orderFilter.status}`,
                  deferredOrderKeyword.trim() ? `关键词 ${deferredOrderKeyword.trim()}` : '关键词不限',
                  `排序 ${orderSortLabel} · ${sortDirectionLabel(orderFilter.sortDir)}`,
                  formatRangeSummary('下单时间', orderFilter.startTime, orderFilter.endTime),
                ]}
              />
            </div>

            {tableLoading ? <div className="loading-state">订单数据加载中...</div> : displayedOrders.length > 0 ? <div className="admin-table compact-admin-table">
              <div className="admin-table-head admin-orders-head print-hidden">
                <span>订单</span>
                <span>买家与时间</span>
                <span>商品明细</span>
                <span>状态与金额</span>
              </div>
              {displayedOrders.map((order) => <div className="table-row admin-data-row admin-orders-row" key={order.orderId}>
              <div className="admin-cell">
                <strong>订单 #{order.orderId}</strong>
              </div>
              <div className="admin-cell">
                <small>买家：{order.buyerName}</small>
                <small>下单时间：{formatDate(order.orderTime)}</small>
              </div>
              <div className="admin-cell">
                <small>{order.items.map((item) => `${item.productName} / 卖家：${item.sellerName}`).join('；')}</small>
              </div>
              <div className="row-actions admin-action-stack">
                <span className={`status-pill ${statusClass(order.orderStatus)}`}>{order.orderStatus}</span>
                <strong>{formatPrice(order.totalPrice)}</strong>
              </div>
            </div>)}</div> : <div className="empty-note">{archivedOrders.length > 0 && !showArchivedRecords ? '当前仅剩归档联调订单，点击“显示归档记录”后可继续查看历史样例。' : '当前筛选下没有匹配订单。'}</div>}
          </div>
        )}

        {activeTab === 'reports' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="admin-section-head">
                <div>
                  <h3>举报筛选</h3>
                  <p>当前举报结果会按照这里的时间范围和状态导出，不再依赖顶部全局按钮。</p>
                </div>
                <div className="admin-local-toolbar">
                  <button className="ghost-btn" onClick={resetReportFilter} type="button">清空筛选</button>
                  {renderExportButton('reports')}
                </div>
              </div>
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input name="reportKeyword" onChange={(event) => setReportFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="举报人 / 商品 / 卖家 / 原因" value={reportFilter.keyword} /></label>
                <label>举报状态<select name="reportStatusFilter" onChange={(event) => setReportFilter((current) => ({ ...current, status: event.target.value }))} value={reportFilter.status}>{reportStatuses.map((item) => <option key={item} value={item}>{item}</option>)}</select></label>
                <label>举报开始时间<input name="reportStartTime" onChange={(event) => setReportFilter((current) => ({ ...current, startTime: event.target.value }))} placeholder="选择举报开始日期和时间" title="选择举报开始日期和时间" type="datetime-local" value={reportFilter.startTime} /></label>
                <label>举报结束时间<input name="reportEndTime" onChange={(event) => setReportFilter((current) => ({ ...current, endTime: event.target.value }))} placeholder="选择举报结束日期和时间" title="选择举报结束日期和时间" type="datetime-local" value={reportFilter.endTime} /></label>
                <label>排序列<select name="reportSortBy" onChange={(event) => setReportFilter((current) => ({ ...current, sortBy: event.target.value }))} value={reportFilter.sortBy}>{reportSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select name="reportSortDir" onChange={(event) => setReportFilter((current) => ({ ...current, sortDir: event.target.value }))} value={reportFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
              <div className="status-tabs">
                {reportStatuses.map((item) => (
                  <button
                    className={reportFilter.status === item ? 'status-tab active' : 'status-tab'}
                    key={item}
                    onClick={() => setReportFilter((current) => ({ ...current, status: item }))}
                    type="button"
                  >
                    {item}
                  </button>
                ))}
              </div>
              <ScopeSummaryStrip
                items={[
                  `当前结果 ${displayedReports.length} 条举报`,
                  reportFilter.status === '全部' ? '状态不限' : `状态 ${reportFilter.status}`,
                  deferredReportKeyword.trim() ? `关键词 ${deferredReportKeyword.trim()}` : '关键词不限',
                  `排序 ${reportSortLabel} · ${sortDirectionLabel(reportFilter.sortDir)}`,
                  formatRangeSummary('举报时间', reportFilter.startTime, reportFilter.endTime),
                ]}
              />
            </div>

            {tableLoading ? <div className="loading-state">举报数据加载中...</div> : displayedReports.length > 0 ? <div className="admin-table compact-admin-table" ref={reportsWorkspaceRef}>
              <div className="admin-table-head admin-reports-head print-hidden">
                <span>商品与举报</span>
                <span>举报信息</span>
                <span>处理状态</span>
                <span>操作</span>
              </div>
              {displayedReports.map((report) => <div className={`table-row admin-data-row admin-reports-row ${sellerWorkbenchFocus?.tab === 'reports' && sellerWorkbenchFocus?.username === report.sellerName ? 'is-focused-seller' : ''}`.trim()} key={report.reportId}>
              <div className="admin-cell">
                <strong>{report.productName}</strong>
              </div>
              <div className="admin-cell">
                <small>举报人：{report.reporterName}</small>
                <small>卖家：{report.sellerName}</small>
                <small>{report.reason}</small>
              </div>
              <div className="admin-cell">
                <span className={`status-pill ${statusClass(report.status)}`}>{report.status}</span>
                {report.status !== '待处理' && <small>{report.processedNote || '已处理'}</small>}
              </div>
              <div className="row-actions print-hidden admin-action-stack">
                {report.status === '待处理' ? <>
                  <button className="primary-btn" onClick={() => openDialog({ action: 'report', targetId: report.reportId, note: '举报成立', title: '确认举报成立', description: '举报成立后对应商品会自动下架。', confirmLabel: '确认成立', tone: 'danger', extra: { approved: true } })} type="button">成立</button>
                  <button className="ghost-btn" onClick={() => openDialog({ action: 'report', targetId: report.reportId, note: '举报不成立', title: '确认驳回举报', description: '驳回后商品保持当前状态。', confirmLabel: '确认驳回', extra: { approved: false } })} type="button">驳回</button>
                </> : <span className="summary-pill">已处理</span>}
                {report.status === '待处理' && (
                  <>
                    <button
                      className="ghost-btn"
                      disabled={actionLoading === `ai-report-${report.reportId}`}
                      onClick={() => generateReportAuditSuggestion(report.reportId)}
                      type="button"
                    >
                      {actionLoading === `ai-report-${report.reportId}` ? '生成中...' : 'AI 举报建议'}
                    </button>
                    <AuditSuggestionCard
                      applyLabel={buildAuditApplyLabel(reportAuditSuggestions[report.reportId])}
                      onApply={
                        canApplyAuditSuggestion(reportAuditSuggestions[report.reportId])
                          ? () => applyReportAuditSuggestion(report.reportId)
                          : null
                      }
                      suggestion={reportAuditSuggestions[report.reportId]}
                    />
                  </>
                )}
              </div>
            </div>)}</div> : <div className="empty-note">{archivedReports.length > 0 && !showArchivedRecords ? '当前仅剩归档联调举报，点击“显示归档记录”后可继续查看历史样例。' : '当前筛选下没有匹配举报。'}</div>}
          </div>
        )}

        {baseReady && activeTab === 'stats' && (
          <div className="page-stack">
            <ProductInsightPanel
              insight={productInsight}
              loading={actionLoading === 'ai-product-insight'}
              onGenerate={generateProductInsight}
              onQuestionChange={setProductInsightQuestion}
              question={productInsightQuestion}
            />

            <div className="stats-columns">
              <div className="panel inset">
                <h3>热门商品排行</h3>
                <div className="summary-strip">
                  <span>{showAllHotProducts ? '已展开' : '默认展示'} {displayedHotProducts.length} / {hotProductPool.length} 条</span>
                  {hiddenHotProductCount > 0 && <span>还有 {hiddenHotProductCount} 条未展开</span>}
                </div>
                {displayedHotProducts.length > 0
                  ? displayedHotProducts.map((item) => <div className="rank-row" key={`stats-hot-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)
                  : <div className="empty-note">{archivedHotProducts.length > 0 && !showArchivedRecords ? '当前仅剩归档联调商品，点击“显示归档记录”后可继续查看历史样例。' : '当前没有可展示的热门商品。'}</div>}
                {hotProductPool.length > HOT_PRODUCT_DISPLAY_LIMIT && (
                  <button className="ghost-btn block" onClick={() => setShowAllHotProducts((current) => !current)} type="button">
                    {showAllHotProducts ? '收起到前 10 条' : `查看更多（${hiddenHotProductCount}）`}
                  </button>
                )}
              </div>
              <div className="panel inset">
                <h3>用户交易排行</h3>
                {displayedUserTrade.length > 0
                  ? displayedUserTrade.map((item) => <div className="rank-row" key={`stats-user-${item.id}`}><span>{item.name}</span><strong>{formatPrice(item.amount)}</strong></div>)
                  : <div className="empty-note">{archivedUserTrade.length > 0 && !showArchivedRecords ? '当前仅剩归档联调账号的交易排行，点击“显示归档记录”后可继续查看历史样例。' : '当前没有可展示的用户交易排行。'}</div>}
              </div>
              <div className="panel inset">
                <h3>分类销售统计</h3>
                {categorySales.map((item) => <div className="rank-row" key={`stats-category-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
              </div>
            </div>
          </div>
        )}

        {baseReady && activeTab === 'maintenance' && (
          <div className="page-stack">
            <div className="panel inset maintenance-hero">
              <div className="maintenance-hero-copy">
                <p className="eyebrow">运营维护</p>
                <h3>分类、导入与公告集中处理</h3>
                <p>把目录维护、批量导入和公告发布放进同一个工作台，减少来回切换，方便管理员按固定节奏完成日常运营动作。</p>
                <div className="maintenance-badge-row">
                  <span className="summary-pill">置顶公告 {pinnedNoticeCount} 条</span>
                  <span className="summary-pill">草稿类型 {noticeTypeLabel(noticeForm.noticeType)}</span>
                  <span className="summary-pill">{noticeForm.active ? '新公告将立即生效' : '新公告将保持未生效'}</span>
                  {categoryImportFile && <span className="summary-pill">分类文件 {categoryImportFile.name}</span>}
                  {productImportFile && <span className="summary-pill">商品文件 {productImportFile.name}</span>}
                </div>
              </div>

              <div className="stats-grid maintenance-stats-grid">
                <div className="stat-card maintenance-stat-card">
                  <span>分类总数</span>
                  <strong>{categories.length}</strong>
                  <small>用于发布、筛选与统计分析</small>
                </div>
                <div className="stat-card maintenance-stat-card">
                  <span>生效公告</span>
                  <strong>{activeNoticeCount}</strong>
                  <small>当前在前台可见的公告数量</small>
                </div>
                <div className="stat-card maintenance-stat-card">
                  <span>最近分类导入</span>
                  <strong>{latestCategoryImportLabel}</strong>
                  <small>{categoryImportResult ? `失败 ${categoryImportResult.failureCount} 行` : '等待首次导入'}</small>
                </div>
                <div className="stat-card maintenance-stat-card">
                  <span>最近商品导入</span>
                  <strong>{latestProductImportLabel}</strong>
                  <small>{productImportResult ? `失败 ${productImportResult.failureCount} 行` : '等待首次导入'}</small>
                </div>
              </div>
            </div>

            <div className="maintenance-layout">
              <div className="maintenance-stack">
                <form className="compact-form panel inset maintenance-card maintenance-accent-card" onSubmit={saveCategory}>
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">分类中心</p>
                      <h3>新增分类</h3>
                      <p className="maintenance-card-copy">新增后会立刻出现在商品发布和后台筛选中，建议使用稳定、简短、容易理解的命名。</p>
                    </div>
                    <div className="maintenance-chip-row">
                      <span className="summary-pill">当前 {categories.length} 个分类</span>
                      {editingCategoryId && <span className="summary-pill">正在编辑 #{editingCategoryId}</span>}
                    </div>
                  </div>
                  <label>
                    分类名称
                    <input name="categoryName" onChange={(event) => setCategoryName(event.target.value)} placeholder="例如：教材、数码、宿舍生活" value={categoryName} />
                  </label>
                  <p className="helper-text maintenance-helper-copy">分类名会直接影响导入模板、筛选项和统计口径，尽量避免意义重复的同义词。</p>
                  <button className="primary-btn" disabled={actionLoading === 'category-create'} type="submit">{actionLoading === 'category-create' ? '提交中...' : '添加分类'}</button>
                </form>

                <div className="panel inset maintenance-card">
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">批量导入</p>
                      <h3>分类导入</h3>
                      <p className="maintenance-card-copy">适合初始化目录或一次性调整分类结构，导入前建议先下载模板，确保列名与编码一致。</p>
                    </div>
                    <button className="ghost-btn print-hidden" onClick={() => downloadTemplate('categories')} type="button">下载模板</button>
                  </div>
                  <div className="import-box print-hidden maintenance-import-box">
                    <input accept=".csv" name="categoryImportFile" onChange={(event) => setCategoryImportFile(event.target.files?.[0] ?? null)} type="file" />
                    <button className="primary-btn" disabled={actionLoading === 'import-categories'} onClick={() => importCsv('categories')} type="button">{actionLoading === 'import-categories' ? '导入中...' : '导入分类 CSV'}</button>
                  </div>
                  <div className="maintenance-badge-row maintenance-muted-row">
                    <span className="summary-pill">{categoryImportFile ? `已选：${categoryImportFile.name}` : '未选择文件'}</span>
                    <span className="summary-pill">推荐 UTF-8 CSV</span>
                    <span className="summary-pill">仅需 `categoryName` 一列</span>
                  </div>
                </div>

                <ImportResultPanel result={categoryImportResult} title="分类导入结果" />

                <div className="panel inset maintenance-card maintenance-list-card">
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">目录维护</p>
                      <h3>分类维护</h3>
                      <p className="maintenance-card-copy">这里适合做日常微调，例如统一命名、删掉未使用的测试分类，避免运营口径越来越散。</p>
                    </div>
                    <div className="maintenance-chip-row">
                      <span className="summary-pill">共 {categories.length} 项</span>
                    </div>
                  </div>

                  {categories.length > 0 ? (
                    <div className="maintenance-item-list">
                      {categories.map((category) => (
                        <div className="maintenance-item maintenance-category-item" key={category.categoryId}>
                          {editingCategoryId === category.categoryId ? (
                            <div className="inline-editor maintenance-inline-editor">
                              <label>
                                新分类名称
                                <input name={`editCategoryName-${category.categoryId}`} onChange={(event) => setEditingCategoryName(event.target.value)} value={editingCategoryName} />
                              </label>
                              <div className="row-actions print-hidden maintenance-row-actions">
                                <button className="primary-btn" disabled={actionLoading === `category-edit-${category.categoryId}`} onClick={() => saveCategoryEdit(category.categoryId)} type="button">保存</button>
                                <button className="ghost-btn" onClick={() => setEditingCategoryId(null)} type="button">取消</button>
                              </div>
                            </div>
                          ) : (
                            <>
                              <div className="maintenance-item-main">
                                <div className="maintenance-item-title">
                                  <strong>{category.categoryName}</strong>
                                  <span className="summary-pill">ID #{category.categoryId}</span>
                                </div>
                                <p className="maintenance-item-copy">用于商品发布、筛选和后台统计，可随业务变化逐步扩充与整理。</p>
                              </div>
                              <div className="row-actions print-hidden maintenance-row-actions">
                                <button className="ghost-btn" onClick={() => { setEditingCategoryId(category.categoryId); setEditingCategoryName(category.categoryName) }} type="button">重命名</button>
                                <button className="ghost-btn" onClick={() => openDialog({ action: 'delete-category', targetId: category.categoryId, title: '确认删除分类', description: '如果该分类已关联商品，数据库会阻止删除。', confirmLabel: '确认删除', tone: 'danger' })} type="button">删除</button>
                              </div>
                            </>
                          )}
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="empty-note">暂无分类，先创建一个基础分类再开始批量导入商品会更顺手。</div>
                  )}
                </div>
              </div>

              <div className="maintenance-stack">
                <div className="panel inset maintenance-card">
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">批量导入</p>
                      <h3>商品导入</h3>
                      <p className="maintenance-card-copy">适合初始化商品演示数据或批量补录，导入前建议确认卖家账号、分类名和状态字段都已准备好。</p>
                    </div>
                    <button className="ghost-btn print-hidden" onClick={() => downloadTemplate('products')} type="button">下载模板</button>
                  </div>
                  <div className="import-box print-hidden maintenance-import-box">
                    <input accept=".csv" name="productImportFile" onChange={(event) => setProductImportFile(event.target.files?.[0] ?? null)} type="file" />
                    <button className="primary-btn" disabled={actionLoading === 'import-products'} onClick={() => importCsv('products')} type="button">{actionLoading === 'import-products' ? '导入中...' : '导入商品 CSV'}</button>
                  </div>
                  <div className="maintenance-badge-row maintenance-muted-row">
                    <span className="summary-pill">{productImportFile ? `已选：${productImportFile.name}` : '未选择文件'}</span>
                    <span className="summary-pill">支持状态与审核说明</span>
                    <span className="summary-pill">推荐先校验卖家账号</span>
                  </div>
                  <p className="helper-text maintenance-helper-copy">支持商品名称、描述、价格、分类、卖家账号、状态、审核说明、发布时间等列。</p>
                </div>

                <ImportResultPanel result={productImportResult} title="商品导入结果" />

                <form className="compact-form panel inset maintenance-card maintenance-spotlight-card" onSubmit={saveNotice}>
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">公告中心</p>
                      <h3>发布公告</h3>
                      <p className="maintenance-card-copy">支持普通公告和维护通知两类，建议在发布前确认是否立即生效、是否需要置顶，以及文案是否说明清楚影响范围。</p>
                    </div>
                    <div className="maintenance-chip-row">
                      <span className="summary-pill">{noticeTypeLabel(noticeForm.noticeType)}</span>
                      <span className="summary-pill">{noticeForm.active ? '立即生效' : '暂不生效'}</span>
                      {noticeForm.pinned && <span className="summary-pill">首页置顶</span>}
                    </div>
                  </div>

                  <div className="maintenance-form-grid">
                    <label className="maintenance-form-span-2">
                      公告标题
                      <input name="noticeTitle" onChange={(event) => setNoticeForm((current) => ({ ...current, title: event.target.value }))} placeholder="例如：周三晚间系统维护通知" value={noticeForm.title} />
                    </label>

                    <label>
                      公告类型
                      <select name="noticeType" onChange={(event) => setNoticeForm((current) => ({ ...current, noticeType: event.target.value }))} value={noticeForm.noticeType}>
                        <option value="NOTICE">平台公告</option>
                        <option value="MAINTENANCE">系统维护</option>
                      </select>
                    </label>

                    <div className="maintenance-toggle-grid">
                      <label className="toggle-row maintenance-toggle-card">
                        <input checked={noticeForm.active} name="noticeActive" onChange={(event) => setNoticeForm((current) => ({ ...current, active: event.target.checked }))} type="checkbox" />
                        <span>立即生效</span>
                        <small>发布后前台立刻可见</small>
                      </label>
                      <label className="toggle-row maintenance-toggle-card">
                        <input checked={noticeForm.pinned} name="noticePinned" onChange={(event) => setNoticeForm((current) => ({ ...current, pinned: event.target.checked }))} type="checkbox" />
                        <span>置顶显示</span>
                        <small>适合高优先级通知</small>
                      </label>
                    </div>

                    <label className="maintenance-form-span-2">
                      公告内容
                      <textarea name="noticeContent" onChange={(event) => setNoticeForm((current) => ({ ...current, content: event.target.value }))} placeholder="说明影响范围、开始时间、恢复时间和建议操作。" rows="6" value={noticeForm.content} />
                    </label>
                  </div>

                  <button className="primary-btn" disabled={actionLoading === 'notice-create'} type="submit">{actionLoading === 'notice-create' ? '提交中...' : '发布公告'}</button>
                </form>

                <div className="panel inset maintenance-card maintenance-list-card">
                  <div className="maintenance-card-head">
                    <div>
                      <p className="eyebrow">公告历史</p>
                      <h3>公告列表</h3>
                      <p className="maintenance-card-copy">把正在生效、待生效和置顶状态都放在同一行里，管理员可以更快判断是否需要调整展示策略。</p>
                    </div>
                    <div className="maintenance-chip-row">
                      <span className="summary-pill">总计 {notices.length} 条</span>
                      <span className="summary-pill">生效中 {activeNoticeCount} 条</span>
                    </div>
                  </div>

                  {notices.length > 0 ? (
                    <div className="maintenance-item-list">
                      {notices.map((notice) => (
                        <div className="table-row stacked admin-notice-row maintenance-notice-card" key={notice.noticeId}>
                          <div className="admin-notice-body">
                            <div className="summary-strip maintenance-summary-strip">
                              <span className={`status-pill ${notice.noticeStatus === 'ACTIVE' ? 'success' : 'danger'}`}>{notice.noticeStatus === 'ACTIVE' ? '生效中' : '未生效'}</span>
                              <span>{noticeTypeLabel(notice.noticeType)}</span>
                              {notice.pinned && <span>置顶</span>}
                            </div>
                            <strong>{notice.title}</strong>
                            <p>{notice.content}</p>
                            <div className="maintenance-notice-meta">
                              <small>发布人：{notice.createdByName}</small>
                              <small>更新时间：{formatDate(notice.updatedTime || notice.createdTime)}</small>
                            </div>
                          </div>
                          <div className="row-actions print-hidden admin-notice-actions maintenance-row-actions">
                            <button className="ghost-btn" disabled={actionLoading === `notice-status-${notice.noticeId}`} onClick={() => toggleNoticeActive(notice)} type="button">
                              {actionLoading === `notice-status-${notice.noticeId}` ? '提交中...' : notice.noticeStatus === 'ACTIVE' ? '取消生效' : '设为生效'}
                            </button>
                            <button className="ghost-btn" disabled={actionLoading === `notice-pin-${notice.noticeId}`} onClick={() => toggleNoticePinned(notice)} type="button">
                              {actionLoading === `notice-pin-${notice.noticeId}` ? '提交中...' : notice.pinned ? '取消置顶' : '置顶'}
                            </button>
                            <button className="ghost-btn" onClick={() => openDialog({ action: 'delete-notice', targetId: notice.noticeId, title: '确认删除公告', description: '删除后公告将从首页和后台列表移除。', confirmLabel: '确认删除', tone: 'danger' })} type="button">删除</button>
                          </div>
                        </div>
                      ))}
                    </div>
                  ) : (
                    <div className="empty-note">暂无公告。需要对外说明平台动态时，可以直接在上方创建新公告。</div>
                  )}
                </div>
              </div>
            </div>
          </div>
        )}
      </section>
      </section>

      <ActionModal
        confirmLabel={dialog.confirmLabel}
        cancelLabel={dialog.cancelLabel}
        description={dialog.description}
        loading={dialog.open && actionLoading === dialog.action}
        noteLabel={['delete-category', 'delete-notice'].includes(dialog.action) ? undefined : (dialog.noteLabel || '处理说明')}
        notePlaceholder={['delete-category', 'delete-notice'].includes(dialog.action) ? undefined : (dialog.notePlaceholder || '请输入处理说明')}
        noteValue={dialog.note}
        onClose={closeDialog}
        onConfirm={handleDialogConfirm}
        onNoteChange={['delete-category', 'delete-notice'].includes(dialog.action) ? undefined : (value) => setDialog((current) => ({ ...current, note: value }))}
        open={dialog.open}
        title={dialog.title}
        tone={dialog.tone}
      />
    </section>
  )
}

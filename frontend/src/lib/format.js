export function formatPrice(value) {
  const num = Number(value ?? 0)
  return `¥${num.toFixed(2)}`
}

export function formatDate(value) {
  if (!value) {
    return '--'
  }
  return new Intl.DateTimeFormat('zh-CN', {
    year: 'numeric',
    month: '2-digit',
    day: '2-digit',
    hour: '2-digit',
    minute: '2-digit',
  }).format(new Date(value))
}

export function statusClass(status) {
  if (['\u5728\u552e', '\u5df2\u652f\u4ed8', '\u5df2\u5b8c\u6210', '\u5df2\u5904\u7406', 'ACTIVE', 'ORDER', 'ACCEPTED'].includes(status)) {
    return 'success'
  }
  if (['\u5f85\u5ba1\u6838', '\u5f85\u652f\u4ed8', '\u5f85\u5904\u7406', 'PRODUCT_AUDIT', 'REPORT', 'PENDING'].includes(status)) {
    return 'warning'
  }
  if (['\u5df2\u552e', 'NOTICE', 'MAINTENANCE', 'SUPERSEDED'].includes(status)) {
    return 'info'
  }
  return 'danger'
}

export function noticeTypeLabel(type) {
  return type === 'MAINTENANCE' ? '\u7cfb\u7edf\u7ef4\u62a4' : '\u5e73\u53f0\u516c\u544a'
}

export function notificationTypeLabel(type) {
  if (type === 'ORDER') {
    return '\u8ba2\u5355\u52a8\u6001'
  }
  if (type === 'PRODUCT_AUDIT') {
    return '\u5ba1\u6838\u7ed3\u679c'
  }
  if (type === 'REPORT') {
    return '\u4e3e\u62a5\u5904\u7406'
  }
  return '\u7cfb\u7edf\u901a\u77e5'
}

export function sessionStatusLabel(status) {
  if (status === 'ACTIVE') {
    return '\u6709\u6548'
  }
  if (status === 'REVOKED') {
    return '\u5df2\u6ce8\u9500'
  }
  if (status === 'EXPIRED') {
    return '\u5df2\u8fc7\u671f'
  }
  return status || '--'
}

export function listingTypeLabel(type) {
  if (type === 'WANTED') {
    return '\u6c42\u8d2d'
  }
  return '\u51fa\u552e'
}

export function isWantedListingType(type) {
  return type === 'WANTED'
}

function isRatedValue(value) {
  return typeof value === 'number' && Number.isFinite(value)
}

export function formatRatingValue(value) {
  return isRatedValue(value) ? value.toFixed(1) : '\u6682\u65e0\u8bc4\u5206'
}

export function formatRatingCount(ratingCount) {
  const count = typeof ratingCount === 'number' && Number.isFinite(ratingCount) ? ratingCount : 0
  return count > 0 ? `${count}\u6761\u8bc4\u4ef7` : '\u6682\u65e0\u8bc4\u4ef7'
}

export function formatRatingText(value, ratingCount, label = '\u8bc4\u5206') {
  if (!isRatedValue(value)) {
    return `\u6682\u65e0${label}`
  }
  const countText = typeof ratingCount === 'number' && Number.isFinite(ratingCount) && ratingCount > 0
    ? ` \u00b7 ${ratingCount}\u6761\u8bc4\u4ef7`
    : ''
  return `${label} ${value.toFixed(1)}${countText}`
}

export function formatPercent(value) {
  if (typeof value !== 'number' || !Number.isFinite(value)) {
    return '--'
  }
  return new Intl.NumberFormat('zh-CN', {
    style: 'percent',
    minimumFractionDigits: 1,
    maximumFractionDigits: 1,
  }).format(value)
}

export function confidenceLabel(value) {
  const normalized = String(value ?? '').trim().toLowerCase()
  if (!normalized) {
    return '置信度未标注'
  }
  if (normalized.includes('置信')) {
    return String(value)
  }
  if (normalized === 'high') {
    return '高置信度'
  }
  if (normalized === 'medium') {
    return '中等置信度'
  }
  if (normalized === 'low') {
    return '低置信度'
  }
  return String(value)
}

export function modelDisplayName(value) {
  const normalized = String(value ?? '').trim().toLowerCase()
  if (!normalized) {
    return 'AI 辅助模型'
  }
  if (normalized.includes('deepseek') || normalized.includes('gpt') || normalized.includes('flash')) {
    return '智能审核模型'
  }
  return 'AI 辅助模型'
}

export function compactDecisionId(value) {
  const text = String(value ?? '').trim()
  if (!text) {
    return '决策编号未生成'
  }
  const compact = text.replace(/-/g, '')
  if (/^[0-9a-f]{32}$/i.test(compact)) {
    return `决策 #${compact.slice(-8).toUpperCase()}`
  }
  if (text.length > 14) {
    return `决策 #${text.slice(0, 4)}...${text.slice(-6)}`
  }
  return `决策 #${text}`
}

export function auditActionLabel(action) {
  switch (action) {
    case 'APPROVE':
      return '建议通过'
    case 'REJECT':
      return '建议驳回'
    case 'APPROVE_REPORT':
      return '建议举报成立'
    case 'REJECT_REPORT':
      return '建议驳回举报'
    case 'REVIEW_MANUALLY':
      return '建议人工复核'
    default:
      return action || '待判断'
  }
}

export function auditExecutionLabel(action) {
  switch (action) {
    case 'APPROVE':
      return '通过审核'
    case 'REJECT':
      return '驳回审核'
    case 'APPROVE_REPORT':
      return '判定举报成立'
    case 'REJECT_REPORT':
      return '驳回举报'
    case 'REVIEW_MANUALLY':
      return '转人工复核'
    default:
      return action || '执行建议'
  }
}

export function orderLogActionLabel(action) {
  switch (action) {
    case 'CREATE':
    case 'SEED_CREATE':
      return '创建订单'
    case 'PAY':
    case 'SEED_PAY':
      return '订单支付'
    case 'CANCEL':
    case 'SEED_CANCEL':
      return '取消订单'
    case 'AUTO_CANCEL':
      return '超时自动取消'
    case 'REQUEST_CANCEL':
      return '申请取消'
    case 'APPROVE_CANCEL':
      return '同意取消'
    case 'REJECT_CANCEL':
      return '拒绝取消'
    case 'SELLER_DELIVERED':
      return '卖家确认交付'
    case 'COMPLETE':
    case 'ORDER_COMPLETED':
    case 'SEED_FINISH':
      return '完成交易'
    default:
      return action || '状态更新'
  }
}

export function productAuditActionLabel(action) {
  switch (action) {
    case 'CREATE':
    case 'SEED_SUBMIT':
      return '提交审核'
    case 'UPDATE':
      return '修改商品'
    case 'IMPORT':
      return '批量导入'
    case 'AUDIT':
    case 'SEED_APPROVE':
      return '审核通过'
    case 'SEED_REJECT':
      return '审核驳回'
    case 'OFFLINE':
      return '下架商品'
    case 'REPORT_APPROVED':
      return '举报成立下架'
    case 'ORDER_CREATED':
      return '订单锁定库存'
    case 'ORDER_CANCELLED':
      return '订单取消释放库存'
    case 'ORDER_COMPLETED':
    case 'SEED_SOLD':
      return '交易完成'
    default:
      return action || '状态更新'
  }
}

export function businessAuditActionLabel(action) {
  switch (action) {
    case 'INSERT':
      return '新增记录'
    case 'UPDATE':
      return '更新记录'
    case 'DELETE':
      return '删除记录'
    default:
      return action || '数据变更'
  }
}

export function isProbablyCorruptedText(value) {
  const text = String(value ?? '').trim()
  if (!text) {
    return false
  }
  const questionCount = (text.match(/\?/g) ?? []).length
  if (text.includes('\uFFFD') || /锟|�/.test(text)) {
    return true
  }
  if (questionCount >= 4 || questionCount / Math.max(text.length, 1) > 0.28) {
    return true
  }
  return /鐜板湪|鍟嗗搧|涓炬姤|瀹℃牳|浼氳瘽|鏉冮檺/.test(text)
}

export function readableOrFallback(value, fallback) {
  if (!value || isProbablyCorruptedText(value)) {
    return fallback
  }
  return value
}

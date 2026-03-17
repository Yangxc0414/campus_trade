export function formatPrice(value) {
  return new Intl.NumberFormat('zh-CN', {
    style: 'currency',
    currency: 'CNY',
  }).format(value ?? 0)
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
  if (['在售', '已支付', '已完成', '已处理', 'ACTIVE'].includes(status)) {
    return 'success'
  }
  if (['待审核', '待支付', '待处理'].includes(status)) {
    return 'warning'
  }
  if (['已售', 'NOTICE', 'MAINTENANCE'].includes(status)) {
    return 'info'
  }
  return 'danger'
}

export function noticeTypeLabel(type) {
  return type === 'MAINTENANCE' ? '系统维护' : '平台公告'
}

export function sessionStatusLabel(status) {
  if (status === 'ACTIVE') {
    return '有效'
  }
  if (status === 'REVOKED') {
    return '已注销'
  }
  if (status === 'EXPIRED') {
    return '已过期'
  }
  return status || '--'
}

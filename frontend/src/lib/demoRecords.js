const ARCHIVED_USERNAME_PREFIX = '归档-'
const HISTORICAL_DEBUG_KEYWORDS = ['联调样例', '历史联调', '测试样例']

function normalizeText(value) {
  return typeof value === 'string' ? value.trim() : ''
}

export function isArchivedUsername(value) {
  return normalizeText(value).startsWith(ARCHIVED_USERNAME_PREFIX)
}

export function isHistoricalDebugText(value) {
  const text = normalizeText(value)
  if (!text) {
    return false
  }

  return (
    isArchivedUsername(text) ||
    HISTORICAL_DEBUG_KEYWORDS.some((keyword) => text.includes(keyword))
  )
}

export function splitArchivedRecords(records, predicate) {
  const safeRecords = Array.isArray(records) ? records : []
  const visible = []
  const archived = []

  safeRecords.forEach((record) => {
    if (predicate(record)) {
      archived.push(record)
      return
    }
    visible.push(record)
  })

  return { visible, archived }
}

export function isArchivedAdminUser(user) {
  return isArchivedUsername(user?.username)
}

export function isArchivedAdminProduct(product) {
  return (
    isArchivedUsername(product?.sellerName) ||
    isHistoricalDebugText(product?.productName)
  )
}

export function isArchivedAdminOrder(order) {
  return (
    isArchivedUsername(order?.buyerName) ||
    order?.items?.some(
      (item) =>
        isArchivedUsername(item?.sellerName) ||
        isHistoricalDebugText(item?.productName),
    ) === true
  )
}

export function isArchivedAdminReport(report) {
  return (
    isArchivedUsername(report?.reporterName) ||
    isArchivedUsername(report?.sellerName) ||
    isHistoricalDebugText(report?.productName)
  )
}

export function isArchivedSupportConversation(conversation) {
  return isArchivedUsername(conversation?.requesterName)
}

export function isArchivedChatConversation(conversation) {
  return (
    isArchivedUsername(conversation?.peer?.username) ||
    isHistoricalDebugText(conversation?.product?.productName)
  )
}

export function isArchivedHotProduct(item) {
  return isHistoricalDebugText(item?.name)
}

export function isArchivedUserTradeItem(item) {
  return isArchivedUsername(item?.name)
}

export function isArchivedNotification(notification) {
  return (
    isHistoricalDebugText(notification?.title) ||
    isHistoricalDebugText(notification?.content)
  )
}

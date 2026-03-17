import { useDeferredValue, useEffect, useEffectEvent, useState } from 'react'
import { request, requestBlob } from '../api/client'
import ActionModal from '../components/ActionModal'
import FeedbackNotice from '../components/FeedbackNotice'
import { formatDate, formatPrice, noticeTypeLabel, statusClass } from '../lib/format'

const tabs = [
  ['overview', '概览'],
  ['users', '用户'],
  ['products', '商品'],
  ['orders', '订单'],
  ['reports', '举报'],
  ['stats', '统计'],
  ['maintenance', '维护'],
]

const productStatuses = ['全部', '待审核', '在售', '已售', '下架', '已驳回']
const orderStatuses = ['全部', '待支付', '已支付', '已完成', '已取消']
const reportStatuses = ['全部', '待处理', '已处理', '已驳回']
const userRoles = ['全部', 'USER', 'ADMIN']
const sortDirections = [['desc', '降序'], ['asc', '升序']]
const userSortOptions = [['registerTime', '注册时间'], ['username', '用户名'], ['role', '角色'], ['rating', '卖家评分']]
const productSortOptions = [['createTime', '发布时间'], ['productName', '商品名称'], ['price', '价格'], ['sellerName', '卖家'], ['categoryName', '分类']]
const orderSortOptions = [['orderTime', '下单时间'], ['orderId', '订单编号'], ['buyerName', '买家'], ['totalPrice', '总价'], ['orderStatus', '状态']]
const reportSortOptions = [['reportTime', '举报时间'], ['productName', '商品名称'], ['reporterName', '举报人'], ['status', '状态']]

const emptyDialog = { open: false, action: '', targetId: null, note: '', title: '', description: '', confirmLabel: '确认', tone: 'primary', extra: null }
const emptyNoticeForm = { title: '', content: '', noticeType: 'NOTICE', active: true, pinned: false }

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
  return (
    <div className="panel inset">
      <h3>{title}</h3>
      <div className="summary-strip">
        <span>总行数 {result.totalRows}</span>
        <span>成功 {result.successCount}</span>
        <span>失败 {result.failureCount}</span>
      </div>
      {result.messages?.length > 0 && <div className="message-list">{result.messages.map((message, index) => <p key={`${title}-${index}`}>{message}</p>)}</div>}
    </div>
  )
}

export default function AdminPage() {
  const [activeTab, setActiveTab] = useState('overview')
  const [dashboard, setDashboard] = useState(null)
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
  const [tableLoading, setTableLoading] = useState(false)
  const [reloadKey, setReloadKey] = useState(0)
  const [actionLoading, setActionLoading] = useState('')
  const [dialog, setDialog] = useState(emptyDialog)
  const [categoryImportFile, setCategoryImportFile] = useState(null)
  const [productImportFile, setProductImportFile] = useState(null)
  const [categoryImportResult, setCategoryImportResult] = useState(null)
  const [productImportResult, setProductImportResult] = useState(null)

  const [userFilter, setUserFilter] = useState({ keyword: '', role: '全部', sortBy: 'registerTime', sortDir: 'desc' })
  const [productFilter, setProductFilter] = useState({ keyword: '', status: '全部', categoryId: 'all', sortBy: 'createTime', sortDir: 'desc' })
  const [orderFilter, setOrderFilter] = useState({ keyword: '', status: '全部', sortBy: 'orderTime', sortDir: 'desc' })
  const [reportFilter, setReportFilter] = useState({ keyword: '', status: '全部', sortBy: 'reportTime', sortDir: 'desc' })

  const deferredUserKeyword = useDeferredValue(userFilter.keyword)
  const deferredProductKeyword = useDeferredValue(productFilter.keyword)
  const deferredOrderKeyword = useDeferredValue(orderFilter.keyword)
  const deferredReportKeyword = useDeferredValue(reportFilter.keyword)

  const reload = () => setReloadKey((current) => current + 1)
  const openDialog = (config) => setDialog({ ...emptyDialog, open: true, ...config })
  const closeDialog = () => setDialog(emptyDialog)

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
      setUsers(await request(`/admin/users${buildQuery([['keyword', deferredUserKeyword.trim()], ['role', userFilter.role], ['sortBy', userFilter.sortBy], ['sortDir', userFilter.sortDir]])}`))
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
      setProducts(await request(`/admin/products${buildQuery([['keyword', deferredProductKeyword.trim()], ['status', productFilter.status], ['categoryId', productFilter.categoryId], ['sortBy', productFilter.sortBy], ['sortDir', productFilter.sortDir]])}`))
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
      setOrders(await request(`/admin/orders${buildQuery([['keyword', deferredOrderKeyword.trim()], ['status', orderFilter.status], ['sortBy', orderFilter.sortBy], ['sortDir', orderFilter.sortDir]])}`))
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
      setReports(await request(`/admin/reports${buildQuery([['keyword', deferredReportKeyword.trim()], ['status', reportFilter.status], ['sortBy', reportFilter.sortBy], ['sortDir', reportFilter.sortDir]])}`))
    } catch (error) {
      setReports([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setTableLoading(false)
    }
  })

  useEffect(() => { loadBaseData() }, [reloadKey])
  useEffect(() => { if (activeTab === 'users') loadUsers() }, [activeTab, reloadKey, deferredUserKeyword, userFilter.role, userFilter.sortBy, userFilter.sortDir])
  useEffect(() => { if (activeTab === 'products') loadProducts() }, [activeTab, reloadKey, deferredProductKeyword, productFilter.status, productFilter.categoryId, productFilter.sortBy, productFilter.sortDir])
  useEffect(() => { if (activeTab === 'orders') loadOrders() }, [activeTab, reloadKey, deferredOrderKeyword, orderFilter.status, orderFilter.sortBy, orderFilter.sortDir])
  useEffect(() => { if (activeTab === 'reports') loadReports() }, [activeTab, reloadKey, deferredReportKeyword, reportFilter.status, reportFilter.sortBy, reportFilter.sortDir])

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

  const handleDialogConfirm = async () => {
    const requiresNote = ['audit', 'product-status', 'report'].includes(dialog.action)
    if (requiresNote && !dialog.note.trim()) return setFeedback({ type: 'danger', text: '请填写处理说明' })
    setActionLoading(dialog.action || 'dialog')
    try {
      if (dialog.action === 'audit') {
        await request(`/products/${dialog.targetId}/audit`, { method: 'PUT', body: { approved: dialog.extra.approved, auditComment: dialog.note.trim() } })
      }
      if (dialog.action === 'product-status') {
        await request(`/admin/products/${dialog.targetId}/status`, { method: 'PUT', body: { status: dialog.extra.status, auditComment: dialog.note.trim() } })
      }
      if (dialog.action === 'report') {
        await request(`/admin/reports/${dialog.targetId}/process`, { method: 'PUT', body: { approved: dialog.extra.approved, note: dialog.note.trim() } })
      }
      if (dialog.action === 'delete-category') {
        await request(`/categories/${dialog.targetId}`, { method: 'DELETE' })
      }
      if (dialog.action === 'delete-notice') {
        await request(`/admin/notices/${dialog.targetId}`, { method: 'DELETE' })
      }
      setFeedback({ type: 'success', text: '操作已完成' })
      closeDialog()
      reload()
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setActionLoading('')
    }
  }

  const exportCurrentData = async (type) => {
    setActionLoading(`export-${type}`)
    try {
      let path = '/admin/export/stats'
      if (type === 'users') path = `/admin/export/users${buildQuery([['keyword', deferredUserKeyword.trim()], ['role', userFilter.role], ['sortBy', userFilter.sortBy], ['sortDir', userFilter.sortDir]])}`
      if (type === 'products') path = `/admin/export/products${buildQuery([['keyword', deferredProductKeyword.trim()], ['status', productFilter.status], ['categoryId', productFilter.categoryId], ['sortBy', productFilter.sortBy], ['sortDir', productFilter.sortDir]])}`
      if (type === 'orders') path = `/admin/export/orders${buildQuery([['keyword', deferredOrderKeyword.trim()], ['status', orderFilter.status], ['sortBy', orderFilter.sortBy], ['sortDir', orderFilter.sortDir]])}`
      if (type === 'reports') path = `/admin/export/reports${buildQuery([['keyword', deferredReportKeyword.trim()], ['status', reportFilter.status], ['sortBy', reportFilter.sortBy], ['sortDir', reportFilter.sortDir]])}`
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
    downloadTextFile('products_template.csv', '\uFEFFproductName,description,price,categoryName,sellerUsername,status,auditComment,createTime\n高等数学教材,九成新含笔记,28,教材,student,在售,批量导入,2026-03-17 10:00:00\n')
  }

  return (
    <section className="page-stack">
      <section className="panel">
        <div className="section-header section-header-wrap">
          <div>
            <p className="eyebrow">管理后台</p>
            <h1>系统管理、查询分析与数据维护</h1>
            <p className="panel-copy">管理员可以在这里完成角色授权、组合查询、模糊检索、统计分析、网页打印和导入导出。</p>
          </div>
          <div className="action-row print-hidden">
            <button className="ghost-btn" onClick={() => window.print()} type="button">
              打印当前页
            </button>
            <button className="ghost-btn" disabled={actionLoading === `export-${activeTab === 'overview' ? 'stats' : activeTab}`} onClick={() => exportCurrentData(activeTab === 'overview' ? 'stats' : activeTab)} type="button">
              {actionLoading === `export-${activeTab === 'overview' ? 'stats' : activeTab}` ? '导出中...' : '导出当前页 CSV'}
            </button>
          </div>
        </div>

        <div className="status-tabs print-hidden">
          {tabs.map(([key, label]) => (
            <button className={activeTab === key ? 'status-tab active' : 'status-tab'} key={key} onClick={() => setActiveTab(key)} type="button">
              {label}
            </button>
          ))}
        </div>

        <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

        {baseLoading && <div className="loading-state">后台数据加载中...</div>}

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

            <div className="stats-columns">
              <div className="panel inset">
                <h3>热门商品排行</h3>
                {hotProducts.map((item) => <div className="rank-row" key={`hot-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
              </div>
              <div className="panel inset">
                <h3>用户交易排行</h3>
                {userTrade.map((item) => <div className="rank-row" key={`trade-${item.id}`}><span>{item.name}</span><strong>{formatPrice(item.amount)}</strong></div>)}
              </div>
              <div className="panel inset">
                <h3>分类销售统计</h3>
                {categorySales.map((item) => <div className="rank-row" key={`category-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
              </div>
            </div>
          </div>
        )}

        {activeTab === 'users' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input onChange={(event) => setUserFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="用户名 / 邮箱 / 手机号" value={userFilter.keyword} /></label>
                <label>用户角色<select onChange={(event) => setUserFilter((current) => ({ ...current, role: event.target.value }))} value={userFilter.role}>{userRoles.map((role) => <option key={role} value={role}>{role}</option>)}</select></label>
                <label>排序列<select onChange={(event) => setUserFilter((current) => ({ ...current, sortBy: event.target.value }))} value={userFilter.sortBy}>{userSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select onChange={(event) => setUserFilter((current) => ({ ...current, sortDir: event.target.value }))} value={userFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
            </div>

            {tableLoading ? <div className="loading-state">用户数据加载中...</div> : <div className="admin-table">{users.map((item) => {
              const summary = userTradeSummaries[item.userId]
              return <div className="table-row stacked" key={item.userId}>
                <div>
                  <strong>{item.username}</strong>
                  <p>{item.email || '未填写邮箱'} / {item.phone || '未填写手机号'}</p>
                  <small>角色 {item.role} / 注册于 {formatDate(item.registerTime)} / 卖家评分 {item.rating?.toFixed?.(1) ?? '0.0'}</small>
                  {summary && <div className="summary-strip">
                    <span>交易总额 {formatPrice(summary.totalTradeAmount)}</span>
                    <span>购买订单 {summary.buyerOrderCount}</span>
                    <span>完成订单 {summary.completedOrderCount}</span>
                    <span>卖出相关订单 {summary.sellerOrderCount}</span>
                  </div>}
                </div>
                <div className="row-actions print-hidden">
                  <select disabled={actionLoading === `role-${item.userId}`} onChange={(event) => updateRole(item.userId, event.target.value)} value={item.role}>
                    <option value="USER">USER</option>
                    <option value="ADMIN">ADMIN</option>
                  </select>
                  <button className="ghost-btn" disabled={actionLoading === `summary-${item.userId}`} onClick={() => loadTradeSummary(item.userId)} type="button">
                    {actionLoading === `summary-${item.userId}` ? '加载中...' : '交易概览'}
                  </button>
                </div>
              </div>
            })}</div>}
          </div>
        )}

        {activeTab === 'products' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input onChange={(event) => setProductFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="商品名称或描述" value={productFilter.keyword} /></label>
                <label>分类<select onChange={(event) => setProductFilter((current) => ({ ...current, categoryId: event.target.value }))} value={productFilter.categoryId}><option value="all">全部分类</option>{categories.map((category) => <option key={category.categoryId} value={category.categoryId}>{category.categoryName}</option>)}</select></label>
                <label>排序列<select onChange={(event) => setProductFilter((current) => ({ ...current, sortBy: event.target.value }))} value={productFilter.sortBy}>{productSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select onChange={(event) => setProductFilter((current) => ({ ...current, sortDir: event.target.value }))} value={productFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
              <div className="status-tabs">{productStatuses.map((item) => <button className={productFilter.status === item ? 'status-tab active' : 'status-tab'} key={item} onClick={() => setProductFilter((current) => ({ ...current, status: item }))} type="button">{item}</button>)}</div>
            </div>

            {tableLoading ? <div className="loading-state">商品数据加载中...</div> : <div className="admin-table">{products.map((item) => <div className="table-row stacked" key={item.productId}>
              <div>
                <strong>{item.productName}</strong>
                <p>{item.description || '暂无描述'}</p>
                <small>{item.sellerName} / {item.categoryName} / {formatPrice(item.price)} / {formatDate(item.createTime)}</small>
                <div className="summary-strip">
                  <span className={`status-pill ${statusClass(item.status)}`}>{item.status}</span>
                  <span>审核说明：{item.auditComment || '暂无'}</span>
                </div>
              </div>
              <div className="row-actions print-hidden">
                {item.status === '待审核' && <>
                  <button className="primary-btn" onClick={() => openDialog({ action: 'audit', targetId: item.productId, note: '审核通过', title: '确认通过审核', description: '审核通过后商品会进入公开在售状态。', confirmLabel: '确认通过', extra: { approved: true } })} type="button">通过</button>
                  <button className="ghost-btn" onClick={() => openDialog({ action: 'audit', targetId: item.productId, note: '审核未通过', title: '确认驳回商品', description: '驳回后商品不会出现在公开列表。', confirmLabel: '确认驳回', tone: 'danger', extra: { approved: false } })} type="button">驳回</button>
                </>}
                {item.status === '在售' && <button className="ghost-btn" onClick={() => openDialog({ action: 'product-status', targetId: item.productId, note: '管理员下架商品', title: '确认下架商品', description: '下架后商品会从公开列表中隐藏。', confirmLabel: '确认下架', tone: 'danger', extra: { status: '下架' } })} type="button">下架</button>}
              </div>
            </div>)}</div>}
          </div>
        )}

        {activeTab === 'orders' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input onChange={(event) => setOrderFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="订单号 / 买家 / 商品 / 卖家" value={orderFilter.keyword} /></label>
                <label>订单状态<select onChange={(event) => setOrderFilter((current) => ({ ...current, status: event.target.value }))} value={orderFilter.status}>{orderStatuses.map((item) => <option key={item} value={item}>{item}</option>)}</select></label>
                <label>排序列<select onChange={(event) => setOrderFilter((current) => ({ ...current, sortBy: event.target.value }))} value={orderFilter.sortBy}>{orderSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select onChange={(event) => setOrderFilter((current) => ({ ...current, sortDir: event.target.value }))} value={orderFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
            </div>

            {tableLoading ? <div className="loading-state">订单数据加载中...</div> : <div className="admin-table">{orders.map((order) => <div className="table-row stacked" key={order.orderId}>
              <div>
                <strong>订单 #{order.orderId}</strong>
                <p>买家：{order.buyerName} / 下单时间：{formatDate(order.orderTime)}</p>
                <small>{order.items.map((item) => `${item.productName} / 卖家：${item.sellerName}`).join('；')}</small>
              </div>
              <div className="row-actions">
                <span className={`status-pill ${statusClass(order.orderStatus)}`}>{order.orderStatus}</span>
                <strong>{formatPrice(order.totalPrice)}</strong>
              </div>
            </div>)}</div>}
          </div>
        )}

        {activeTab === 'reports' && (
          <div className="page-stack">
            <div className="panel inset print-hidden">
              <div className="filter-toolbar filter-toolbar-admin">
                <label>模糊查询<input onChange={(event) => setReportFilter((current) => ({ ...current, keyword: event.target.value }))} placeholder="举报人 / 商品 / 卖家 / 原因" value={reportFilter.keyword} /></label>
                <label>举报状态<select onChange={(event) => setReportFilter((current) => ({ ...current, status: event.target.value }))} value={reportFilter.status}>{reportStatuses.map((item) => <option key={item} value={item}>{item}</option>)}</select></label>
                <label>排序列<select onChange={(event) => setReportFilter((current) => ({ ...current, sortBy: event.target.value }))} value={reportFilter.sortBy}>{reportSortOptions.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
                <label>排序方向<select onChange={(event) => setReportFilter((current) => ({ ...current, sortDir: event.target.value }))} value={reportFilter.sortDir}>{sortDirections.map(([value, label]) => <option key={value} value={value}>{label}</option>)}</select></label>
              </div>
            </div>

            {tableLoading ? <div className="loading-state">举报数据加载中...</div> : <div className="admin-table">{reports.map((report) => <div className="table-row stacked" key={report.reportId}>
              <div>
                <strong>{report.productName}</strong>
                <p>举报人：{report.reporterName} / 卖家：{report.sellerName}</p>
                <small>{report.reason}</small>
              </div>
              <div className="row-actions print-hidden">
                <span className={`status-pill ${statusClass(report.status)}`}>{report.status}</span>
                {report.status === '待处理' ? <>
                  <button className="primary-btn" onClick={() => openDialog({ action: 'report', targetId: report.reportId, note: '举报成立', title: '确认举报成立', description: '举报成立后对应商品会自动下架。', confirmLabel: '确认成立', tone: 'danger', extra: { approved: true } })} type="button">成立</button>
                  <button className="ghost-btn" onClick={() => openDialog({ action: 'report', targetId: report.reportId, note: '举报不成立', title: '确认驳回举报', description: '驳回后商品保持当前状态。', confirmLabel: '确认驳回', extra: { approved: false } })} type="button">驳回</button>
                </> : <small>{report.processedNote || '已处理'}</small>}
              </div>
            </div>)}</div>}
          </div>
        )}

        {baseReady && activeTab === 'stats' && (
          <div className="stats-columns">
            <div className="panel inset">
              <h3>热门商品排行</h3>
              {hotProducts.map((item) => <div className="rank-row" key={`stats-hot-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
            </div>
            <div className="panel inset">
              <h3>用户交易排行</h3>
              {userTrade.map((item) => <div className="rank-row" key={`stats-user-${item.id}`}><span>{item.name}</span><strong>{formatPrice(item.amount)}</strong></div>)}
            </div>
            <div className="panel inset">
              <h3>分类销售统计</h3>
              {categorySales.map((item) => <div className="rank-row" key={`stats-category-${item.id}`}><span>{item.name}</span><strong>{item.count}</strong></div>)}
            </div>
          </div>
        )}

        {baseReady && activeTab === 'maintenance' && (
          <div className="maintenance-layout">
            <div className="maintenance-stack">
              <form className="compact-form panel inset" onSubmit={saveCategory}>
                <h3>新增分类</h3>
                <label>分类名称<input onChange={(event) => setCategoryName(event.target.value)} value={categoryName} /></label>
                <button className="primary-btn" disabled={actionLoading === 'category-create'} type="submit">{actionLoading === 'category-create' ? '提交中...' : '添加分类'}</button>
              </form>

              <div className="panel inset">
                <div className="section-header section-header-wrap">
                  <h3>分类导入</h3>
                  <button className="ghost-btn print-hidden" onClick={() => downloadTemplate('categories')} type="button">下载模板</button>
                </div>
                <div className="import-box print-hidden">
                  <input accept=".csv" onChange={(event) => setCategoryImportFile(event.target.files?.[0] ?? null)} type="file" />
                  <button className="primary-btn" disabled={actionLoading === 'import-categories'} onClick={() => importCsv('categories')} type="button">{actionLoading === 'import-categories' ? '导入中...' : '导入分类 CSV'}</button>
                </div>
              </div>

              <ImportResultPanel result={categoryImportResult} title="分类导入结果" />

              <div className="panel inset admin-table">
                <h3>分类维护</h3>
                {categories.map((category) => <div className="table-row" key={category.categoryId}>
                  {editingCategoryId === category.categoryId ? <div className="inline-editor">
                    <input onChange={(event) => setEditingCategoryName(event.target.value)} value={editingCategoryName} />
                    <div className="row-actions print-hidden">
                      <button className="primary-btn" disabled={actionLoading === `category-edit-${category.categoryId}`} onClick={() => saveCategoryEdit(category.categoryId)} type="button">保存</button>
                      <button className="ghost-btn" onClick={() => setEditingCategoryId(null)} type="button">取消</button>
                    </div>
                  </div> : <>
                    <strong>{category.categoryName}</strong>
                    <div className="row-actions print-hidden">
                      <button className="ghost-btn" onClick={() => { setEditingCategoryId(category.categoryId); setEditingCategoryName(category.categoryName) }} type="button">重命名</button>
                      <button className="ghost-btn" onClick={() => openDialog({ action: 'delete-category', targetId: category.categoryId, title: '确认删除分类', description: '如果该分类已关联商品，数据库会阻止删除。', confirmLabel: '确认删除', tone: 'danger' })} type="button">删除</button>
                    </div>
                  </>}
                </div>)}
              </div>
            </div>

            <div className="maintenance-stack">
              <div className="panel inset">
                <div className="section-header section-header-wrap">
                  <h3>商品导入</h3>
                  <button className="ghost-btn print-hidden" onClick={() => downloadTemplate('products')} type="button">下载模板</button>
                </div>
                <div className="import-box print-hidden">
                  <input accept=".csv" onChange={(event) => setProductImportFile(event.target.files?.[0] ?? null)} type="file" />
                  <button className="primary-btn" disabled={actionLoading === 'import-products'} onClick={() => importCsv('products')} type="button">{actionLoading === 'import-products' ? '导入中...' : '导入商品 CSV'}</button>
                </div>
                <p className="helper-text">支持商品名称、描述、价格、分类、卖家账号、状态、审核说明、发布时间等列。</p>
              </div>

              <ImportResultPanel result={productImportResult} title="商品导入结果" />

              <form className="compact-form panel inset" onSubmit={saveNotice}>
                <h3>发布公告</h3>
                <label>公告标题<input onChange={(event) => setNoticeForm((current) => ({ ...current, title: event.target.value }))} value={noticeForm.title} /></label>
                <label>公告类型<select onChange={(event) => setNoticeForm((current) => ({ ...current, noticeType: event.target.value }))} value={noticeForm.noticeType}><option value="NOTICE">平台公告</option><option value="MAINTENANCE">系统维护</option></select></label>
                <label className="toggle-row"><input checked={noticeForm.active} onChange={(event) => setNoticeForm((current) => ({ ...current, active: event.target.checked }))} type="checkbox" /><span>立即生效</span></label>
                <label className="toggle-row"><input checked={noticeForm.pinned} onChange={(event) => setNoticeForm((current) => ({ ...current, pinned: event.target.checked }))} type="checkbox" /><span>置顶显示</span></label>
                <label>公告内容<textarea onChange={(event) => setNoticeForm((current) => ({ ...current, content: event.target.value }))} rows="5" value={noticeForm.content} /></label>
                <button className="primary-btn" disabled={actionLoading === 'notice-create'} type="submit">{actionLoading === 'notice-create' ? '提交中...' : '发布公告'}</button>
              </form>

              <div className="panel inset admin-table">
                <h3>公告列表</h3>
                {notices.map((notice) => <div className="table-row stacked" key={notice.noticeId}>
                  <div>
                    <div className="summary-strip">
                      <span className={`status-pill ${notice.noticeStatus === 'ACTIVE' ? 'success' : 'danger'}`}>{notice.noticeStatus === 'ACTIVE' ? '生效中' : '未生效'}</span>
                      <span>{noticeTypeLabel(notice.noticeType)}</span>
                      {notice.pinned && <span>置顶</span>}
                    </div>
                    <strong>{notice.title}</strong>
                    <p>{notice.content}</p>
                    <small>{notice.createdByName} / {formatDate(notice.updatedTime || notice.createdTime)}</small>
                  </div>
                  <div className="row-actions print-hidden">
                    <button className="ghost-btn" onClick={() => openDialog({ action: 'delete-notice', targetId: notice.noticeId, title: '确认删除公告', description: '删除后公告将从首页和后台列表移除。', confirmLabel: '确认删除', tone: 'danger' })} type="button">删除</button>
                  </div>
                </div>)}
              </div>
            </div>
          </div>
        )}
      </section>

      <ActionModal
        confirmLabel={dialog.confirmLabel}
        description={dialog.description}
        loading={dialog.open && actionLoading === dialog.action}
        noteLabel={['delete-category', 'delete-notice'].includes(dialog.action) ? undefined : '处理说明'}
        notePlaceholder={['delete-category', 'delete-notice'].includes(dialog.action) ? undefined : '请输入处理说明'}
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

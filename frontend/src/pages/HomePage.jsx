import { startTransition, useDeferredValue, useEffect, useEffectEvent, useRef, useState } from 'react'
import { useLocation, useNavigate, useSearchParams } from 'react-router-dom'
import { request } from '../api/client'
import ProductCard from '../components/ProductCard'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { isArchivedAdminProduct, splitArchivedRecords } from '../lib/demoRecords'
import { formatDate, noticeTypeLabel } from '../lib/format'

const statusOptions = ['全部', '待审核', '在售', '已售', '下架', '已驳回']
const sortOptions = [
  ['createTime', '按发布时间'],
  ['price', '按价格'],
  ['productName', '按名称'],
  ['sellerRating', '按评分'],
]
const sortDirections = [
  ['desc', '降序'],
  ['asc', '升序'],
]
const listingTypeOptions = [
  ['all', '全部类型'],
  ['SALE', '出售'],
  ['WANTED', '求购'],
]
const gridModes = [
  ['four', '一行 4 个'],
  ['eight', '一行 8 个'],
]
const GRID_MODE_STORAGE_KEY = 'campus-trade-home-grid-mode'
const GRID_MODE_BATCH = {
  four: { initial: 16, step: 8 },
  eight: { initial: 24, step: 16 },
}

function GridModeIcon({ mode }) {
  const cells = mode === 'eight' ? 8 : 4

  return (
    <span aria-hidden="true" className={`grid-mode-icon grid-mode-icon-${mode}`}>
      {Array.from({ length: cells }).map((_, index) => (
        <span key={`${mode}-${index}`} />
      ))}
    </span>
  )
}

export default function HomePage() {
  const location = useLocation()
  const navigate = useNavigate()
  const [searchParams, setSearchParams] = useSearchParams()
  const { isAuthenticated, isAdmin } = useAuth()
  const syncingFiltersFromUrlRef = useRef(true)
  const resultsPanelRef = useRef(null)
  const hasFilterScrollReadyRef = useRef(false)

  const [categories, setCategories] = useState([])
  const [products, setProducts] = useState([])
  const [notices, setNotices] = useState([])
  const [keyword, setKeyword] = useState('')
  const [selectedCategory, setSelectedCategory] = useState('all')
  const [listingType, setListingType] = useState('all')
  const [status, setStatus] = useState('全部')
  const [mine, setMine] = useState(false)
  const [sortBy, setSortBy] = useState('createTime')
  const [sortDir, setSortDir] = useState('desc')
  const [gridMode, setGridMode] = useState(() => {
    if (typeof window === 'undefined') {
      return 'four'
    }
    return window.localStorage.getItem(GRID_MODE_STORAGE_KEY) === 'eight' ? 'eight' : 'four'
  })
  const [showArchivedRecords, setShowArchivedRecords] = useState(false)
  const [showAdvancedFilters, setShowAdvancedFilters] = useState(false)
  const [showAllNotices, setShowAllNotices] = useState(false)
  const [visibleCount, setVisibleCount] = useState(GRID_MODE_BATCH.four.initial)
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })

  useEffect(() => {
    if (!location.state?.feedback) {
      return
    }
    setFeedback(location.state.feedback)
    navigate(location.pathname + location.search, { replace: true, state: null })
  }, [location.pathname, location.search, location.state, navigate])

  const deferredKeyword = useDeferredValue(keyword)

  const loadMetaData = useEffectEvent(async () => {
    try {
      const [categoryData, noticeData] = await Promise.all([request('/categories'), request('/notices')])
      setCategories(categoryData)
      setNotices(noticeData)
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    }
  })

  const loadProducts = useEffectEvent(async () => {
    setLoading(true)
    setFeedback({ type: '', text: '' })
    try {
      const params = new URLSearchParams()
      if (deferredKeyword.trim()) {
        params.set('keyword', deferredKeyword.trim())
      }
      if (selectedCategory !== 'all') {
        params.set('categoryId', selectedCategory)
      }
      if (listingType !== 'all') {
        params.set('listingType', listingType)
      }
      if (mine) {
        params.set('mine', 'true')
      }
      if ((mine || isAdmin) && status !== '全部') {
        params.set('status', status)
      }
      params.set('sortBy', sortBy)
      params.set('sortDir', sortDir)

      const data = await request(`/products?${params.toString()}`)
      startTransition(() => setProducts(data))
    } catch (error) {
      setProducts([])
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  })

  useEffect(() => {
    loadMetaData()
  }, [])

  useEffect(() => {
    syncingFiltersFromUrlRef.current = true
    const nextKeyword = searchParams.get('keyword') ?? ''
    const nextCategory = searchParams.get('categoryId') ?? 'all'
    const nextListingType = searchParams.get('listingType') ?? 'all'
    const nextSortBy = searchParams.get('sortBy')
    const nextSortDir = searchParams.get('sortDir')
    const nextMine = isAuthenticated && searchParams.get('mine') === 'true'
    const nextStatus = searchParams.get('status')

    setKeyword(nextKeyword)
    setSelectedCategory(nextCategory)
    setListingType(listingTypeOptions.some(([value]) => value === nextListingType) ? nextListingType : 'all')
    setSortBy(sortOptions.some(([value]) => value === nextSortBy) ? nextSortBy : 'createTime')
    setSortDir(sortDirections.some(([value]) => value === nextSortDir) ? nextSortDir : 'desc')
    setMine(nextMine)
    setStatus(statusOptions.includes(nextStatus) ? nextStatus : '全部')
  }, [isAuthenticated, searchParams])

  useEffect(() => {
    if (syncingFiltersFromUrlRef.current) {
      syncingFiltersFromUrlRef.current = false
      return
    }

    const nextParams = new URLSearchParams()
    const normalizedKeyword = keyword.trim()

    if (normalizedKeyword) {
      nextParams.set('keyword', normalizedKeyword)
    }
    if (selectedCategory !== 'all') {
      nextParams.set('categoryId', selectedCategory)
    }
    if (listingType !== 'all') {
      nextParams.set('listingType', listingType)
    }
    if (sortBy !== 'createTime') {
      nextParams.set('sortBy', sortBy)
    }
    if (sortDir !== 'desc') {
      nextParams.set('sortDir', sortDir)
    }
    if (mine) {
      nextParams.set('mine', 'true')
    }
    if ((mine || isAdmin) && status !== '全部') {
      nextParams.set('status', status)
    }

    if (searchParams.toString() !== nextParams.toString()) {
      setSearchParams(nextParams, { replace: true })
    }
  }, [keyword, selectedCategory, listingType, sortBy, sortDir, mine, status, isAdmin, searchParams, setSearchParams])

  useEffect(() => {
    loadProducts()
  }, [deferredKeyword, selectedCategory, listingType, status, mine, isAdmin, sortBy, sortDir])

  useEffect(() => {
    if (typeof window === 'undefined') {
      return
    }
    window.localStorage.setItem(GRID_MODE_STORAGE_KEY, gridMode)
  }, [gridMode])

  useEffect(() => {
    const batch = GRID_MODE_BATCH[gridMode] || GRID_MODE_BATCH.four
    setVisibleCount(batch.initial)
  }, [deferredKeyword, selectedCategory, listingType, status, mine, sortBy, sortDir, gridMode, showArchivedRecords])

  useEffect(() => {
    if (!hasFilterScrollReadyRef.current) {
      hasFilterScrollReadyRef.current = true
      return
    }
    resultsPanelRef.current?.scrollIntoView({ behavior: 'smooth', block: 'start' })
  }, [selectedCategory, listingType, status, mine, sortBy, sortDir, showArchivedRecords])

  const toggleMine = () => {
    if (!isAuthenticated) {
      navigate('/auth?redirect=/')
      return
    }
    setMine((current) => !current)
  }

  const goPublish = () => {
    navigate(isAuthenticated ? '/publish' : '/auth?redirect=/publish')
  }

  const resetFilters = () => {
    setKeyword('')
    setSelectedCategory('all')
    setListingType('all')
    setStatus('全部')
    setMine(false)
    setSortBy('createTime')
    setSortDir('desc')
    setShowAdvancedFilters(false)
    setFeedback({ type: '', text: '' })
  }

  const selectedCategoryName =
    selectedCategory === 'all'
      ? '全部分类'
      : categories.find((item) => String(item.categoryId) === String(selectedCategory))?.categoryName || '全部分类'
  const selectedListingTypeLabel = listingTypeOptions.find(([value]) => value === listingType)?.[1] || '全部类型'
  const sortLabel = sortOptions.find(([value]) => value === sortBy)?.[1] || '按发布时间'
  const sortDirectionLabel = sortDirections.find(([value]) => value === sortDir)?.[1] || '降序'
  const advancedFilterCount = Number(mine) + Number(listingType !== 'all') + Number((mine || isAdmin) && status !== '全部')
  const gridModeSummaryLabel = gridMode === 'eight' ? '8 列' : '4 列'
  const { visible: activeProducts, archived: archivedProducts } = splitArchivedRecords(products, isArchivedAdminProduct)
  const archivedProductCount = archivedProducts.length
  const productPool = showArchivedRecords ? products : activeProducts
  const visibleProducts = productPool.slice(0, visibleCount)
  const remainingProductCount = Math.max(productPool.length - visibleProducts.length, 0)
  const loadMoreStep = (GRID_MODE_BATCH[gridMode] || GRID_MODE_BATCH.four).step
  const featuredNotices = notices.filter((notice) => notice.pinned || notice.noticeType === 'MAINTENANCE')
  const primaryNotices = featuredNotices.length > 0 ? featuredNotices : notices.slice(0, 1)
  const regularNotices = notices.filter((notice) => !primaryNotices.some((item) => item.noticeId === notice.noticeId))
  const visibleNotices = showAllNotices ? regularNotices : regularNotices.slice(0, 2)
  const hasNotices = notices.length > 0
  const homeMarketLayoutClassName = [
    'home-market-layout',
    `home-market-layout-${gridMode}`,
    hasNotices ? '' : 'home-market-layout-single',
  ]
    .filter(Boolean)
    .join(' ')

  return (
    <section className="page-stack">
      {!isAuthenticated && (
        <section className="hero-panel panel hero-panel-home">
          <div className="hero-panel-content">
            <p className="eyebrow">Campus Trading Hub</p>
            <h1>校园闲置出售和求购都能在这里完成。</h1>
            <p className="hero-copy">
              这版首页把搜索、分类、出售/求购切换和排序都放在最前面。你既可以找别人正在卖的，也可以直接看谁在发“我想收”。
            </p>
            <div className="hero-badges">
              <span className="hero-badge">出售单与求购单并行</span>
              <span className="hero-badge">管理员审核</span>
              <span className="hero-badge">商品咨询消息中心</span>
            </div>
            <div className="hero-actions">
              <button className="primary-btn" onClick={goPublish} type="button">
                发布出售 / 求购
              </button>
            </div>
          </div>

          <div className="hero-stats hero-stats-home">
            <div className="stat-card">
              <strong>{productPool.length}</strong>
              <span>当前结果数</span>
            </div>
            <div className="stat-card">
              <strong>{categories.length}</strong>
              <span>平台分类</span>
            </div>
            <div className="stat-card">
              <strong>{notices.length}</strong>
              <span>公告条数</span>
            </div>
          </div>
        </section>
      )}

      <section className={homeMarketLayoutClassName}>
        <div className="home-market-main page-stack">
          <section className="panel controls-panel home-search-panel">
            <div className="section-header section-header-wrap">
              <div>
                <p className="eyebrow">先搜索</p>
                <h2>{isAuthenticated ? '先筛选，再决定要看出售还是求购' : '先搜内容，再看匹配的出售和求购'}</h2>
                <p className="panel-copy">
                  首页默认支持关键词、分类、发布类型和排序。更细的状态筛选仍保留在“我的发布”和管理员视角下。
                </p>
              </div>
              <div className="home-filter-actions">
                <button className="ghost-btn" onClick={toggleMine} type="button">
                  {mine ? '查看全站发布' : '只看我的发布'}
                </button>
                <button className="ghost-btn" onClick={() => setShowAdvancedFilters((current) => !current)} type="button">
                  {showAdvancedFilters ? '收起更多条件' : `更多条件${advancedFilterCount > 0 ? ` (${advancedFilterCount})` : ''}`}
                </button>
                <button className="text-link" onClick={resetFilters} type="button">
                  恢复默认
                </button>
                {isAdmin && archivedProductCount > 0 && (
                  <button className="ghost-btn" onClick={() => setShowArchivedRecords((current) => !current)} type="button">
                    {showArchivedRecords ? '隐藏归档联调发布' : `显示归档联调发布（${archivedProductCount}）`}
                  </button>
                )}
              </div>
            </div>

            <div className="search-box home-search-box">
              <input
                name="productKeyword"
                onChange={(event) => setKeyword(event.target.value)}
                placeholder="搜索商品名、求购关键词、型号、课程教材或描述"
                value={keyword}
              />
            </div>

            <div className="status-tabs">
              {listingTypeOptions.map(([value, label]) => (
                <button
                  className={listingType === value ? 'status-tab active' : 'status-tab'}
                  key={value}
                  onClick={() => setListingType(value)}
                  type="button"
                >
                  {label}
                </button>
              ))}
            </div>

            {isAuthenticated && (
              <div className="home-returning-strip">
                <span className="summary-pill">{mine ? '当前：我的发布' : '当前：全站广场'}</span>
                <span className="summary-pill">{productPool.length} 条结果</span>
                <span className="summary-pill">{selectedCategoryName}</span>
                <span className="summary-pill">{selectedListingTypeLabel}</span>
                {isAdmin && archivedProductCount > 0 && !showArchivedRecords && <span className="summary-pill">已隐藏归档联调发布</span>}
              </div>
            )}

            <div className="filter-toolbar home-primary-toolbar">
              <label>
                分类
                <select name="categoryId" onChange={(event) => setSelectedCategory(event.target.value)} value={selectedCategory}>
                  <option value="all">全部分类</option>
                  {categories.map((category) => (
                    <option key={category.categoryId} value={category.categoryId}>
                      {category.categoryName}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                排序方式
                <select name="sortBy" onChange={(event) => setSortBy(event.target.value)} value={sortBy}>
                  {sortOptions.map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </label>
              <label>
                排序方向
                <select name="sortDir" onChange={(event) => setSortDir(event.target.value)} value={sortDir}>
                  {sortDirections.map(([value, label]) => (
                    <option key={value} value={value}>
                      {label}
                    </option>
                  ))}
                </select>
              </label>
            </div>

            {showAdvancedFilters && (
              <div className="home-advanced-filters">
                <div className="summary-strip">
                  <span>{mine ? '当前只看我的发布' : '当前浏览全站广场'}</span>
                  {deferredKeyword.trim() && <span>关键词：{deferredKeyword.trim()}</span>}
                  {listingType !== 'all' && <span>类型：{selectedListingTypeLabel}</span>}
                  {(mine || isAdmin) && status !== '全部' && <span>状态：{status}</span>}
                </div>

                {(mine || isAdmin) && (
                  <div className="status-tabs">
                    {statusOptions.map((item) => (
                      <button
                        className={status === item ? 'status-tab active' : 'status-tab'}
                        key={item}
                        onClick={() => setStatus(item)}
                        type="button"
                      >
                        {item}
                      </button>
                    ))}
                  </div>
                )}
              </div>
            )}
          </section>

          <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

          <section className="panel home-results-panel" ref={resultsPanelRef}>
            <section className="section-intro home-results-intro">
            <div>
              <p className="eyebrow">交易广场</p>
              <h2>{mine ? '我的发布' : '出售 / 求购广场'}</h2>
              <p className="section-copy">
                现在同一入口会同时展示出售单和求购单。你可以按类型切换，也可以直接看混合结果。
              </p>
            </div>
            <div className="section-intro-actions home-results-actions">
              <div aria-label="商品排列方式" className="product-grid-switch" role="group">
                {gridModes.map(([value, label]) => (
                  <button
                    aria-label={label}
                    aria-pressed={gridMode === value}
                    className={gridMode === value ? 'active' : ''}
                    key={value}
                    onClick={() => setGridMode(value)}
                    title={label}
                    type="button"
                  >
                    <GridModeIcon mode={value} />
                  </button>
                ))}
              </div>
              <span className="summary-pill">{loading ? '加载中' : `${productPool.length} 条发布`}</span>
              <span className="summary-pill">{gridModeSummaryLabel}</span>
              <span className="summary-pill">{selectedCategoryName}</span>
              <span className="summary-pill">{selectedListingTypeLabel}</span>
              <span className="summary-pill">
                {sortLabel} · {sortDirectionLabel}
              </span>
            </div>
          </section>

          {loading ? (
            <div className="panel loading-state">发布列表加载中...</div>
          ) : (
            <section className={`product-grid product-grid-${gridMode}`}>
              {visibleProducts.length > 0 ? (
                visibleProducts.map((product) => (
                  <ProductCard allowImage={!mine || ['在售', '已售'].includes(product.status)} key={product.productId} product={product} />
                ))
              ) : (
                <div className="panel empty-state home-results-empty-state">
                  <h3>{isAdmin && archivedProductCount > 0 && !showArchivedRecords ? '当前仅剩归档联调发布' : '当前筛选下没有匹配的发布'}</h3>
                  <p>
                    {isAdmin && archivedProductCount > 0 && !showArchivedRecords
                      ? '点击上方“显示归档联调发布”后，可以继续查看历史联调样例。'
                      : '可以切换到其他分类、类型或直接去发布新的出售单/求购单。'}
                  </p>
                  <div className="action-row center-actions">
                    <button className="ghost-btn" onClick={resetFilters} type="button">
                      清空筛选
                    </button>
                    <button className="primary-btn" onClick={goPublish} type="button">
                      发布出售 / 求购
                    </button>
                  </div>
                </div>
              )}
            </section>
          )}

          {!loading && productPool.length > 0 && (
            <div className="home-results-footer">
              <span className="summary-pill home-results-count-note">
                已显示 {visibleProducts.length} / {productPool.length} 条发布
              </span>
              {remainingProductCount > 0 ? (
                <button className="ghost-btn" onClick={() => setVisibleCount((current) => current + loadMoreStep)} type="button">
                  再加载 {Math.min(loadMoreStep, remainingProductCount)} 条
                </button>
              ) : (
                <span className="summary-pill home-results-count-note">已经到底了，筛选条件下的结果已全部展示</span>
              )}
            </div>
          )}
          </section>
        </div>

        {hasNotices && (
          <aside className="home-notice-column">
            <section className="panel home-notice-panel">
              <div className="section-header section-header-wrap">
                <div>
                  <p className="eyebrow">Notices</p>
                  <h2>重点提醒</h2>
                  <p className="panel-copy">置顶公告和维护通知优先展示，普通公告折叠在下方。</p>
                </div>
                <span className="summary-pill">{primaryNotices.length} 条重点提醒</span>
              </div>

              <div className="home-notice-list">
                {primaryNotices.map((notice) => (
                  <article className="home-notice-item" key={notice.noticeId}>
                    <div className="notice-meta">
                      <span className={`status-pill ${notice.noticeType === 'MAINTENANCE' ? 'warning' : 'info'}`}>
                        {noticeTypeLabel(notice.noticeType)}
                      </span>
                      <small>{formatDate(notice.updatedTime || notice.createdTime)}</small>
                    </div>
                    <strong>{notice.title}</strong>
                    <p>{notice.content}</p>
                  </article>
                ))}
              </div>

              {regularNotices.length > 0 && (
                <div className="home-notice-collapsible">
                  <button className="ghost-btn block" onClick={() => setShowAllNotices((current) => !current)} type="button">
                    {showAllNotices ? '收起普通公告' : `展开普通公告 (${regularNotices.length})`}
                  </button>

                  {showAllNotices && (
                    <div className="home-notice-list compact">
                      {visibleNotices.map((notice) => (
                        <article className="home-notice-item subtle" key={notice.noticeId}>
                          <div className="notice-meta">
                            <span className={`status-pill ${notice.noticeType === 'MAINTENANCE' ? 'warning' : 'info'}`}>
                              {noticeTypeLabel(notice.noticeType)}
                            </span>
                            <small>{formatDate(notice.updatedTime || notice.createdTime)}</small>
                          </div>
                          <strong>{notice.title}</strong>
                          <p>{notice.content}</p>
                        </article>
                      ))}
                    </div>
                  )}
                </div>
              )}
            </section>
          </aside>
        )}
      </section>
    </section>
  )
}

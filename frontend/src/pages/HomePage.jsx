import { startTransition, useDeferredValue, useEffect, useEffectEvent, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { request } from '../api/client'
import ProductCard from '../components/ProductCard'
import FeedbackNotice from '../components/FeedbackNotice'
import { useAuth } from '../context/auth-context'
import { formatDate, noticeTypeLabel } from '../lib/format'

const statusOptions = ['全部', '待审核', '在售', '已售', '下架', '已驳回']
const sortOptions = [
  ['createTime', '按发布时间'],
  ['price', '按价格'],
  ['productName', '按商品名称'],
  ['sellerRating', '按卖家评分'],
]
const sortDirections = [
  ['desc', '降序'],
  ['asc', '升序'],
]

export default function HomePage() {
  const navigate = useNavigate()
  const { isAuthenticated, isAdmin, user } = useAuth()
  const [categories, setCategories] = useState([])
  const [products, setProducts] = useState([])
  const [notices, setNotices] = useState([])
  const [keyword, setKeyword] = useState('')
  const [selectedCategory, setSelectedCategory] = useState('all')
  const [status, setStatus] = useState('全部')
  const [mine, setMine] = useState(false)
  const [sortBy, setSortBy] = useState('createTime')
  const [sortDir, setSortDir] = useState('desc')
  const [loading, setLoading] = useState(true)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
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
    loadProducts()
  }, [deferredKeyword, selectedCategory, status, mine, isAdmin, sortBy, sortDir])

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
    setStatus('全部')
    setMine(false)
    setSortBy('createTime')
    setSortDir('desc')
    setFeedback({ type: '', text: '' })
  }

  const selectedCategoryName =
    selectedCategory === 'all'
      ? '全部分类'
      : categories.find((item) => String(item.categoryId) === String(selectedCategory))?.categoryName || '全部分类'

  return (
    <section className="page-stack">
      <section className="hero-panel panel">
        <div>
          <p className="eyebrow">Campus Trading Hub</p>
          <h1>把仍然好用的校园闲置，交给真正需要它的人。</h1>
          <p className="hero-copy">
            平台基于 Oracle 11g 持久化商品、订单、评价、举报、会话与公告数据，支持普通用户交易流转，也支持管理员审核、
            授权、统计和维护。
          </p>
          <div className="hero-badges">
            <span className="hero-badge">Oracle 11g 全量持久化</span>
            <span className="hero-badge">管理员审核与授权</span>
            <span className="hero-badge">组合查询与排序</span>
          </div>
          <div className="hero-actions">
            <button className="primary-btn" onClick={goPublish} type="button">
              发布商品
            </button>
            <button className="ghost-btn" onClick={toggleMine} type="button">
              {mine ? '查看平台商品' : '查看我的发布'}
            </button>
          </div>
        </div>

        <div className="hero-stats">
          <div className="stat-card">
            <strong>{products.length}</strong>
            <span>{mine ? '当前筛选下的我的商品' : '当前可浏览商品'}</span>
          </div>
          <div className="stat-card">
            <strong>{categories.length}</strong>
            <span>平台分类数量</span>
          </div>
          <div className="stat-card">
            <strong>{isAuthenticated ? user?.username : '游客'}</strong>
            <span>{isAdmin ? '管理员视角' : '当前身份'}</span>
          </div>
        </div>
      </section>

      {notices.length > 0 && (
        <>
          <section className="section-intro">
            <div>
              <p className="eyebrow">Notices</p>
              <h2>平台公告</h2>
              <p className="section-copy">集中展示公告、维护通知和测试账号说明，避免重要信息分散在页面角落。</p>
            </div>
            <div className="section-intro-actions">
              <span className="summary-pill">共 {notices.length} 条公告</span>
            </div>
          </section>

          <section className="notice-grid">
            {notices.map((notice) => (
              <article className="panel notice-card" key={notice.noticeId}>
                <div className="notice-meta">
                  <span className={`status-pill ${notice.noticeType === 'MAINTENANCE' ? 'warning' : 'info'}`}>
                    {noticeTypeLabel(notice.noticeType)}
                  </span>
                  <small>{formatDate(notice.updatedTime || notice.createdTime)}</small>
                </div>
                <h3>{notice.title}</h3>
                <p>{notice.content}</p>
              </article>
            ))}
          </section>
        </>
      )}

      <section className="panel controls-panel">
        <div className="search-box">
          <input
            onChange={(event) => setKeyword(event.target.value)}
            placeholder="输入商品名称或描述关键字进行模糊查询"
            value={keyword}
          />
        </div>

        <div className="filter-toolbar">
          <label>
            分类
            <select onChange={(event) => setSelectedCategory(event.target.value)} value={selectedCategory}>
              <option value="all">全部分类</option>
              {categories.map((category) => (
                <option key={category.categoryId} value={category.categoryId}>
                  {category.categoryName}
                </option>
              ))}
            </select>
          </label>
          <label>
            排序列
            <select onChange={(event) => setSortBy(event.target.value)} value={sortBy}>
              {sortOptions.map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
          <label>
            排序方向
            <select onChange={(event) => setSortDir(event.target.value)} value={sortDir}>
              {sortDirections.map(([value, label]) => (
                <option key={value} value={value}>
                  {label}
                </option>
              ))}
            </select>
          </label>
        </div>

        <div className="filter-summary">
          <span>{mine ? '当前查看：我的商品' : '当前查看：平台商品'}</span>
          <span>分类：{selectedCategoryName}</span>
          <span>
            排序：{sortOptions.find(([value]) => value === sortBy)?.[1]} / {sortDirections.find(([value]) => value === sortDir)?.[1]}
          </span>
          {deferredKeyword.trim() && <span>关键字：{deferredKeyword.trim()}</span>}
          {(mine || isAdmin) && status !== '全部' && <span>状态：{status}</span>}
          <button className="text-link" onClick={resetFilters} type="button">
            重置筛选
          </button>
        </div>

        <div className="chip-row">
          <button className={selectedCategory === 'all' ? 'chip active' : 'chip'} onClick={() => setSelectedCategory('all')} type="button">
            全部分类
          </button>
          {categories.map((category) => (
            <button
              className={String(selectedCategory) === String(category.categoryId) ? 'chip active' : 'chip'}
              key={category.categoryId}
              onClick={() => setSelectedCategory(String(category.categoryId))}
              type="button"
            >
              {category.categoryName}
            </button>
          ))}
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
      </section>

      <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

      <section className="section-intro">
        <div>
          <p className="eyebrow">Marketplace</p>
          <h2>{mine ? '我的商品' : '商品广场'}</h2>
          <p className="section-copy">支持关键词、分类、状态和排序组合筛选，公开视图默认只展示可浏览商品。</p>
        </div>
        <div className="section-intro-actions">
          <span className="summary-pill">{loading ? '加载中' : `${products.length} 件商品`}</span>
          <span className="summary-pill">{selectedCategoryName}</span>
        </div>
      </section>

      {loading ? (
        <div className="panel loading-state">商品列表加载中...</div>
      ) : (
        <section className="product-grid">
          {products.length > 0 ? (
            products.map((product) => (
              <ProductCard allowImage={!mine || ['在售', '已售'].includes(product.status)} key={product.productId} product={product} />
            ))
          ) : (
            <div className="panel empty-state">
              <h3>当前筛选条件下没有商品</h3>
              <p>可以尝试切换分类、状态或排序方式，也可以直接发布一件新的商品。</p>
              <div className="action-row center-actions">
                <button className="ghost-btn" onClick={resetFilters} type="button">
                  清空筛选
                </button>
                <button className="primary-btn" onClick={goPublish} type="button">
                  发布商品
                </button>
              </div>
            </div>
          )}
        </section>
      )}
    </section>
  )
}

import { useEffect, useEffectEvent, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import FeedbackNotice from '../components/FeedbackNotice'
import { request } from '../api/client'

export default function PublishPage() {
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const productId = searchParams.get('productId')
  const [categories, setCategories] = useState([])
  const [form, setForm] = useState({
    productName: '',
    description: '',
    price: '',
    categoryId: '',
    image: null,
  })
  const [loading, setLoading] = useState(Boolean(productId))
  const [saving, setSaving] = useState(false)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [existingImage, setExistingImage] = useState(false)

  const loadPage = useEffectEvent(async () => {
    setLoading(true)
    try {
      const categoryData = await request('/categories')
      setCategories(categoryData)

      if (productId) {
        const detail = await request(`/products/${productId}`)
        setForm({
          productName: detail.productName,
          description: detail.description || '',
          price: detail.price,
          categoryId: String(detail.category.categoryId),
          image: null,
        })
        setExistingImage(detail.hasImage)
      } else if (categoryData.length > 0) {
        setForm((current) => ({ ...current, categoryId: String(categoryData[0].categoryId) }))
      }
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setLoading(false)
    }
  })

  useEffect(() => {
    loadPage()
  }, [productId])

  const handleChange = (event) => {
    const { name, value } = event.target
    setForm((current) => ({ ...current, [name]: value }))
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!form.productName.trim() || !form.price || !form.categoryId) {
      setFeedback({ type: 'danger', text: '请完整填写商品名称、价格和分类' })
      return
    }

    setSaving(true)
    setFeedback({ type: '', text: '' })
    try {
      const payload = new FormData()
      payload.append('productName', form.productName.trim())
      payload.append('description', form.description.trim())
      payload.append('price', form.price)
      payload.append('categoryId', form.categoryId)
      if (form.image) {
        payload.append('image', form.image)
      }

      const response = await request(productId ? `/products/${productId}` : '/products', {
        method: productId ? 'PUT' : 'POST',
        body: payload,
        formData: true,
      })
      navigate(`/products/${response.productId}`)
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setSaving(false)
    }
  }

  if (loading) {
    return <div className="panel loading-state">发布页加载中...</div>
  }

  return (
    <section className="panel form-page">
      <div className="section-header">
        <div>
          <p className="eyebrow">商品管理</p>
          <h1>{productId ? '编辑商品' : '发布商品'}</h1>
          <p className="panel-copy">统一录入商品标题、价格、分类、描述和图片，提交后会和 Oracle 11g 中的审核与商品数据保持同步。</p>
        </div>
      </div>

      <div className="summary-strip publish-hints">
        <span>{productId ? '编辑模式' : '发布模式'}</span>
        <span>{categories.length} 个分类可选</span>
        <span>{form.image ? `待上传：${form.image.name}` : existingImage ? '已存在商品图片' : '当前未选择图片'}</span>
      </div>

      <form className="publish-grid" onSubmit={handleSubmit}>
        <label>
          商品名称
          <input name="productName" onChange={handleChange} placeholder="例如：九成新专业教材" value={form.productName} />
        </label>

        <label>
          分类
          <select name="categoryId" onChange={handleChange} value={form.categoryId}>
            {categories.map((category) => (
              <option key={category.categoryId} value={category.categoryId}>
                {category.categoryName}
              </option>
            ))}
          </select>
        </label>

        <label>
          价格
          <input min="0.01" name="price" onChange={handleChange} placeholder="例如：28.00" step="0.01" type="number" value={form.price} />
        </label>

        <label className="full-width">
          商品描述
          <textarea name="description" onChange={handleChange} placeholder="补充成色、适用场景、交易说明等信息" rows="6" value={form.description} />
        </label>

        <label className="full-width upload-box">
          商品图片
          <input
            accept="image/*"
            onChange={(event) => setForm((current) => ({ ...current, image: event.target.files?.[0] ?? null }))}
            type="file"
          />
          <small>{form.image?.name || (existingImage ? '当前商品已上传图片' : '暂未选择图片')}</small>
        </label>

        <div className="full-width">
          <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />
        </div>

        <div className="full-width action-row">
          <button className="ghost-btn" onClick={() => navigate(-1)} type="button">
            返回上一页
          </button>
          <button className="primary-btn" disabled={saving} type="submit">
            {saving ? '提交中...' : productId ? '保存修改' : '提交审核'}
          </button>
        </div>
      </form>
    </section>
  )
}

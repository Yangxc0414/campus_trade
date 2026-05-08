import { useEffect, useEffectEvent, useState } from 'react'
import { useNavigate, useSearchParams } from 'react-router-dom'
import { request } from '../api/client'
import FeedbackNotice from '../components/FeedbackNotice'
import { confidenceLabel, listingTypeLabel, modelDisplayName } from '../lib/format'
import { useAuth } from '../context/auth-context'

function modeCopy(listingType) {
  if (listingType === 'WANTED') {
    return {
      pageTitle: '发布求购单',
      pageCopy: '填写你想收什么、预算多少、希望收几件。通过审核后，其他用户可以直接联系你沟通。',
      stepTitle: '求购核心信息',
      stepCopy: '先把想收的物品、期望价格和数量说明清楚。',
      nameLabel: '求购标题',
      namePlaceholder: '例如：想收 iPad 9 / 二手专业课教材',
      priceLabel: '期望价格',
      pricePlaceholder: '例如：800.00',
      quantityModeLabel: '求购数量模式',
      singleLabel: '单件求购',
      multipleLabel: '多件求购',
      quantityLabel: '求购数量',
      quantityPlaceholder: '例如：3',
      detailTitle: '补充你的需求',
      detailCopy: '建议把成色、型号、预算区间、交付地点和接受范围写清楚。',
      descriptionLabel: '求购描述',
      descriptionPlaceholder: '补充期望成色、型号、预算、交付时间地点等信息',
      imageLabel: '参考图片',
      imageHint: '可上传参考图，也可以不传',
      summaryTitle: '求购摘要',
      quantitySummarySingle: '单件求购',
      quantitySummaryMulti: (quantity) => `多件求购 · 共 ${quantity || 0} 件`,
      sideHint: '求购单审核通过后，暂不支持直接下单，其他用户将通过聊天联系你。',
    }
  }

  return {
    pageTitle: '发布商品',
    pageCopy: '先填写卖什么、卖多少钱，再补充描述和图片，发布流程更清晰。',
    stepTitle: '交易核心信息',
    stepCopy: '先确定卖什么、卖多少钱，以及这是单件还是多件商品。',
    nameLabel: '商品名称',
    namePlaceholder: '例如：九成新专业教材',
    priceLabel: '价格',
    pricePlaceholder: '例如：28.00',
    quantityModeLabel: '商品数量模式',
    singleLabel: '单件商品',
    multipleLabel: '多件同款商品',
    quantityLabel: '发布数量',
    quantityPlaceholder: '例如：10',
    detailTitle: '展示与补充信息',
    detailCopy: '描述和图片放在后面填写，方便你先把交易信息定下来。',
    descriptionLabel: '商品描述',
    descriptionPlaceholder: '补充成色、适用场景、交易说明等信息',
    imageLabel: '商品图片',
    imageHint: '建议上传清晰图片',
    summaryTitle: '发布摘要',
    quantitySummarySingle: '单件商品',
    quantitySummaryMulti: (quantity) => `多件商品 · 共 ${quantity || 0} 件`,
    sideHint: '多件商品会根据已成交数量自动变更状态，单件商品在交易完成后直接进入已售状态。',
  }
}

export default function PublishPage() {
  const { isAdmin } = useAuth()
  const [searchParams] = useSearchParams()
  const navigate = useNavigate()
  const productId = searchParams.get('productId')

  const [categories, setCategories] = useState([])
  const [form, setForm] = useState({
    productName: '',
    description: '',
    price: '',
    categoryId: '',
    listingType: 'SALE',
    singleItem: true,
    totalQuantity: '1',
    image: null,
  })
  const [loading, setLoading] = useState(Boolean(productId))
  const [saving, setSaving] = useState(false)
  const [aiDrafting, setAiDrafting] = useState(false)
  const [aiSuggestion, setAiSuggestion] = useState(null)
  const [feedback, setFeedback] = useState({ type: '', text: '' })
  const [existingImage, setExistingImage] = useState(false)
  const [imagePreviewUrl, setImagePreviewUrl] = useState('')
  const [inventorySnapshot, setInventorySnapshot] = useState(null)

  const copy = modeCopy(form.listingType)
  const isWantedListing = form.listingType === 'WANTED'
  const coreReady = Boolean(form.productName.trim() && form.price && form.categoryId)
  const quantityReady = form.singleItem || (Number.isInteger(Number(form.totalQuantity)) && Number(form.totalQuantity) >= 2)
  const detailReady = Boolean(form.description.trim() || form.image || existingImage)
  const committedInventory = (inventorySnapshot?.soldQuantity ?? 0) + (inventorySnapshot?.reservedQuantity ?? 0)
  const listingTypeRequiresSale = Boolean(productId) && committedInventory > 0
  const hasImageForAi = Boolean(form.image || existingImage)
  const inventorySnapshotTitle = isWantedListing ? '求购状态' : '库存快照'
  const inventorySnapshotItems = inventorySnapshot
    ? isWantedListing
      ? [
          `目标 ${inventorySnapshot.totalQuantity} 件`,
          `当前求购 ${inventorySnapshot.availableQuantity} 件`,
          '修改后将重新审核',
        ]
      : [
          `已售 ${inventorySnapshot.soldQuantity}`,
          `锁定 ${inventorySnapshot.reservedQuantity}`,
          `剩余 ${inventorySnapshot.availableQuantity}`,
        ]
    : []

  const loadPage = useEffectEvent(async () => {
    setLoading(true)
    try {
      setAiSuggestion(null)
      const categoryData = await request('/categories')
      setCategories(categoryData)

      if (productId) {
        const detail = await request(`/products/${productId}`)
        setForm({
          productName: detail.productName,
          description: detail.description || '',
          price: detail.price,
          categoryId: String(detail.category.categoryId),
          listingType: detail.listingType || 'SALE',
          singleItem: detail.singleItem,
          totalQuantity: String(detail.totalQuantity ?? 1),
          image: null,
        })
        setExistingImage(detail.hasImage)
        setInventorySnapshot({
          totalQuantity: detail.totalQuantity ?? 1,
          soldQuantity: detail.soldQuantity ?? 0,
          reservedQuantity: detail.reservedQuantity ?? 0,
          availableQuantity: detail.availableQuantity ?? 0,
        })
      } else if (categoryData.length > 0) {
        setForm((current) => ({ ...current, categoryId: String(categoryData[0].categoryId) }))
        setInventorySnapshot(null)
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

  useEffect(() => {
    if (!form.image) {
      setImagePreviewUrl('')
      return undefined
    }

    const previewUrl = window.URL.createObjectURL(form.image)
    setImagePreviewUrl(previewUrl)

    return () => {
      window.URL.revokeObjectURL(previewUrl)
    }
  }, [form.image])

  const handleChange = (event) => {
    const { name, value } = event.target
    setForm((current) => ({ ...current, [name]: value }))
  }

  const handleSingleItemChange = (singleItem) => {
    setForm((current) => ({
      ...current,
      singleItem,
      totalQuantity: singleItem ? '1' : current.totalQuantity === '1' ? '2' : current.totalQuantity,
    }))
  }

  const handleGenerateAiDraft = async () => {
    setAiDrafting(true)
    setFeedback({ type: '', text: '' })
    try {
      const response = await request('/ai/publish-assistant/draft', {
        method: 'POST',
        body: {
          productName: form.productName.trim() || null,
          description: form.description.trim() || null,
          price: form.price ? Number(form.price) : null,
          categoryId: form.categoryId ? Number(form.categoryId) : null,
          listingType: form.listingType,
          singleItem: form.singleItem,
          totalQuantity: form.singleItem ? 1 : (form.totalQuantity ? Number(form.totalQuantity) : null),
          hasImage: hasImageForAi,
        },
      })
      setAiSuggestion(response)
      setFeedback({ type: 'success', text: 'AI 草稿已生成，你可以按需应用标题或描述。' })
    } catch (error) {
      setFeedback({ type: 'danger', text: error.message })
    } finally {
      setAiDrafting(false)
    }
  }

  const applyAiSuggestion = (field) => {
    const value = field === 'productName' ? aiSuggestion?.suggestedTitle : aiSuggestion?.suggestedDescription
    if (!value) {
      return
    }
    setForm((current) => ({ ...current, [field]: value }))
    setFeedback({
      type: 'success',
      text: field === 'productName' ? 'AI 标题已写入表单。' : 'AI 描述已写入表单。',
    })
  }

  const handleSubmit = async (event) => {
    event.preventDefault()
    if (!form.productName.trim() || !form.price || !form.categoryId) {
      setFeedback({ type: 'danger', text: '请完整填写标题、价格和分类' })
      return
    }

    if (!form.singleItem) {
      const totalQuantity = Number(form.totalQuantity)
      if (!Number.isInteger(totalQuantity) || totalQuantity < 2) {
        setFeedback({ type: 'danger', text: '多件模式请填写不少于 2 的数量' })
        return
      }
    }

    setSaving(true)
    setFeedback({ type: '', text: '' })
    try {
      const payload = new FormData()
      payload.append('productName', form.productName.trim())
      payload.append('description', form.description.trim())
      payload.append('price', form.price)
      payload.append('categoryId', form.categoryId)
      payload.append('listingType', form.listingType)
      payload.append('singleItem', String(form.singleItem))
      payload.append('totalQuantity', form.singleItem ? '1' : form.totalQuantity)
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

  if (isAdmin) {
    return (
      <section className="panel form-page">
        <div className="section-header">
          <div>
            <p className="eyebrow">发布管理</p>
            <h1>管理员账号不可直接发布内容</h1>
            <p className="panel-copy">管理员账号仅用于审核、维护和运营管理，不参与前台出售或求购发布。</p>
          </div>
        </div>
      </section>
    )
  }

  return (
    <section className="page-stack">
      <section className="panel form-page">
        <div className="section-header">
          <div>
            <p className="eyebrow">发布管理</p>
            <h1>{productId ? `编辑${listingTypeLabel(form.listingType)}` : copy.pageTitle}</h1>
            <p className="panel-copy">{copy.pageCopy}</p>
          </div>
        </div>

        <div className="publish-layout">
          <form className="publish-form-stack" onSubmit={handleSubmit}>
            <section className="publish-section">
              <div className="section-header">
                <div>
                  <p className="eyebrow">Step 1</p>
                  <h2>{copy.stepTitle}</h2>
                  <p className="panel-copy">{copy.stepCopy}</p>
                </div>
              </div>

              <div className="publish-grid">
                <label>
                  发布类型
                  <select
                    name="listingType"
                    onChange={(event) =>
                      setForm((current) => ({
                        ...current,
                        listingType: event.target.value,
                      }))
                    }
                    value={form.listingType}
                  >
                    <option value="SALE">出售</option>
                    <option disabled={listingTypeRequiresSale} value="WANTED">求购</option>
                  </select>
                  {listingTypeRequiresSale && (
                    <small>
                      {form.listingType === 'SALE'
                        ? '当前商品已有已成交或锁定库存，发布类型只能保持为出售。'
                        : '当前商品存在已成交或锁定库存，请先改回“出售”再保存，避免历史订单无法继续流转。'}
                    </small>
                  )}
                </label>

                <label>
                  {copy.nameLabel}
                  <input name="productName" onChange={handleChange} placeholder={copy.namePlaceholder} value={form.productName} />
                </label>

                <label>
                  {copy.priceLabel}
                  <input min="0.01" name="price" onChange={handleChange} placeholder={copy.pricePlaceholder} step="0.01" type="number" value={form.price} />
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
                  {copy.quantityModeLabel}
                  <select
                    name="singleItemMode"
                    onChange={(event) => handleSingleItemChange(event.target.value === 'single')}
                    value={form.singleItem ? 'single' : 'multiple'}
                  >
                    <option value="single">{copy.singleLabel}</option>
                    <option value="multiple">{copy.multipleLabel}</option>
                  </select>
                </label>

                {!form.singleItem && (
                  <label>
                    {copy.quantityLabel}
                    <input
                      min="2"
                      name="totalQuantity"
                      onChange={handleChange}
                      placeholder={copy.quantityPlaceholder}
                      step="1"
                      type="number"
                      value={form.totalQuantity}
                    />
                  </label>
                )}
              </div>

              <div className="summary-strip publish-checklist">
                <span>{coreReady ? '核心字段已填写' : '待补齐标题、价格、分类'}</span>
                <span>{quantityReady ? '数量模式已确认' : '请确认数量设置'}</span>
                <span>{`当前类型：${listingTypeLabel(form.listingType)}`}</span>
              </div>
            </section>

            <section className="publish-section">
              <div className="section-header">
                <div>
                  <p className="eyebrow">Step 2</p>
                  <h2>{copy.detailTitle}</h2>
                  <p className="panel-copy">{copy.detailCopy}</p>
                </div>
              </div>

              <div className="publish-ai-toolbar">
                <button className="ghost-btn" disabled={aiDrafting} onClick={handleGenerateAiDraft} type="button">
                  {aiDrafting ? 'AI 生成中...' : 'AI 帮我润色'}
                </button>
                <small>AI 只会读取当前表单草稿和分类信息，不会自动发布、下单或修改状态。</small>
              </div>

              <div className="publish-grid">
                <label className="full-width">
                  {copy.descriptionLabel}
                  <textarea name="description" onChange={handleChange} placeholder={copy.descriptionPlaceholder} rows="6" value={form.description} />
                </label>

                <label className="full-width upload-box">
                  {copy.imageLabel}
                  <input
                    accept="image/*"
                    onChange={(event) => setForm((current) => ({ ...current, image: event.target.files?.[0] ?? null }))}
                    type="file"
                  />
                  <small>{form.image?.name || (existingImage ? '当前已上传图片' : copy.imageHint)}</small>
                </label>
                {imagePreviewUrl && (
                  <div className="panel inset full-width">
                    <p className="eyebrow">图片预览</p>
                    <img
                      alt="本地上传预览"
                      src={imagePreviewUrl}
                      style={{ width: '100%', maxHeight: '320px', objectFit: 'cover', borderRadius: '20px' }}
                    />
                  </div>
                )}
              </div>

              <div className="summary-strip publish-checklist">
                <span>{detailReady ? '补充信息已准备' : '建议补充描述或图片'}</span>
                <span>{form.image || existingImage ? '图片已准备' : '暂未上传图片'}</span>
              </div>
            </section>

              {aiSuggestion && (
                <div className="publish-ai-card">
                  <div className="publish-ai-meta">
                    <span>{modelDisplayName(aiSuggestion.model)}</span>
                    <span>{confidenceLabel(aiSuggestion.confidence)}</span>
                    <span>{aiSuggestion.needsHumanReview ? '建议人工再看一眼' : '结果适合直接参考'}</span>
                  </div>

                  <div className="publish-ai-block">
                    <span>AI 建议标题</span>
                    <strong>{aiSuggestion.suggestedTitle || '暂无标题建议'}</strong>
                    <button className="ghost-btn" disabled={!aiSuggestion.suggestedTitle} onClick={() => applyAiSuggestion('productName')} type="button">
                      应用标题
                    </button>
                  </div>

                  <div className="publish-ai-block">
                    <span>AI 建议描述</span>
                    <p>{aiSuggestion.suggestedDescription || '暂无描述建议'}</p>
                    <button className="ghost-btn" disabled={!aiSuggestion.suggestedDescription} onClick={() => applyAiSuggestion('description')} type="button">
                      应用描述
                    </button>
                  </div>

                  {aiSuggestion.missingFields?.length > 0 && (
                    <div>
                      <span className="publish-ai-label">仍需补充</span>
                      <div className="summary-strip compact-summary-strip">
                        {aiSuggestion.missingFields.map((item) => (
                          <span key={item}>{item}</span>
                        ))}
                      </div>
                    </div>
                  )}

                  {aiSuggestion.riskFlags?.length > 0 && (
                    <div>
                      <span className="publish-ai-label">风险提醒</span>
                      <div className="summary-strip compact-summary-strip">
                        {aiSuggestion.riskFlags.map((item) => (
                          <span key={item}>{item}</span>
                        ))}
                      </div>
                    </div>
                  )}

                  {aiSuggestion.improvementTips?.length > 0 && (
                    <div className="publish-ai-list">
                      <span className="publish-ai-label">优化建议</span>
                      <ul>
                        {aiSuggestion.improvementTips.map((item) => (
                          <li key={item}>{item}</li>
                        ))}
                      </ul>
                    </div>
                  )}
                </div>
              )}

            <FeedbackNotice feedback={feedback} onClose={() => setFeedback({ type: '', text: '' })} />

            <div className="action-row">
              <button className="ghost-btn" onClick={() => navigate(-1)} type="button">
                返回上一页
              </button>
              <button className="primary-btn" disabled={saving} type="submit">
                {saving ? '提交中...' : productId ? '保存修改' : '提交审核'}
              </button>
            </div>
          </form>

          <aside className="panel inset publish-sidecard">
            <p className="eyebrow">Publishing Summary</p>
            <h2>{copy.summaryTitle}</h2>
            <div className="summary-list">
              <div>
                <span>当前模式</span>
                <strong>{productId ? '编辑模式' : '发布模式'}</strong>
              </div>
              <div>
                <span>发布类型</span>
                <strong>{listingTypeLabel(form.listingType)}</strong>
              </div>
              <div>
                <span>数量模式</span>
                <strong>{form.singleItem ? copy.quantitySummarySingle : copy.quantitySummaryMulti(form.totalQuantity)}</strong>
              </div>
              <div>
                <span>分类数量</span>
                <strong>{categories.length} 个可选</strong>
              </div>
              <div>
                <span>图片状态</span>
                <strong>{form.image ? '待上传新图片' : existingImage ? '已有图片' : '暂无图片'}</strong>
              </div>
              <div>
                <span>步骤进度</span>
                <strong>{coreReady && quantityReady ? (detailReady ? '可直接提交' : '核心已完成') : '待补核心字段'}</strong>
              </div>
            </div>

            {inventorySnapshot && (
              <>
                <h3>{inventorySnapshotTitle}</h3>
                <div className="summary-strip publish-hints">
                  {inventorySnapshotItems.map((item) => (
                    <span key={item}>{item}</span>
                  ))}
                </div>
              </>
            )}

            <p className="helper-text">{copy.sideHint}</p>
          </aside>
        </div>
      </section>
    </section>
  )
}

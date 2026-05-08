import { formatPercent, formatRatingCount, formatRatingValue } from '../lib/format'

const dimensionItems = [
  ['描述一致', 'descriptionMatchRating'],
  ['沟通效率', 'communicationRating'],
  ['履约准时', 'punctualityRating'],
]

function evidenceLabel(level) {
  if (level === 'high') {
    return '样本充分'
  }
  if (level === 'medium') {
    return '样本中等'
  }
  return '样本较少'
}

function profileTone(level) {
  if (level === '高信誉卖家') {
    return 'positive'
  }
  if (level === '稳定卖家') {
    return 'calm'
  }
  if (level === '需重点关注') {
    return 'warning'
  }
  return 'neutral'
}

function trustBand(score) {
  if (score >= 85) {
    return '可信度较高'
  }
  if (score >= 70) {
    return '整体较稳定'
  }
  if (score >= 55) {
    return '建议结合细节判断'
  }
  return '需谨慎核对'
}

function metricTone(value, reverse = false) {
  const score = typeof value === 'number' && Number.isFinite(value) ? value : 0
  if (reverse) {
    if (score <= 0.08) {
      return 'positive'
    }
    if (score <= 0.2) {
      return 'calm'
    }
    return 'warning'
  }
  if (score >= 0.8) {
    return 'positive'
  }
  if (score >= 0.6) {
    return 'calm'
  }
  return 'warning'
}

function buildUsageTips(summary, perspective) {
  const tips = []
  const evidence = summary.evidenceLevel || 'low'
  const cancellationRate = summary.cancellationRate ?? 0
  const lowRatingReviewRate = summary.lowRatingReviewRate ?? 0
  const reportRate = summary.reportRate ?? 0
  const inventorySellThroughRate = summary.inventorySellThroughRate ?? 0
  const completionRate = summary.completionRate ?? 0
  const disputeFreeRate = summary.disputeFreeRate ?? 1

  if (perspective === 'owner') {
    if (evidence === 'low') {
      tips.push('先积累真实成交和评价样本，画像会比单次高分更稳定。')
    }
    if (cancellationRate >= 0.2) {
      tips.push('减少临时取消和超时未完成订单，完成率会更直接影响买家信任。')
    }
    if (lowRatingReviewRate >= 0.2) {
      tips.push('重点优化商品描述、回复速度和见面履约，这三项最容易拉低评价。')
    }
    if (inventorySellThroughRate <= 0.25 && (summary.saleListingCount ?? 0) >= 4) {
      tips.push('可以先调整定价和描述清晰度，提升商品点击后的转化效率。')
    }
    if (tips.length === 0 && completionRate >= 0.75 && disputeFreeRate >= 0.9) {
      tips.push('当前正向信号不错，继续保持描述一致和及时沟通会更容易成交。')
    }
  } else {
    if (evidence === 'low') {
      tips.push('样本还不多，建议把型号、成色、数量和交付方式聊清楚后再决定。')
    }
    if (lowRatingReviewRate >= 0.2 || cancellationRate >= 0.2 || reportRate >= 0.1) {
      tips.push('先看低分评价、取消记录和成立举报，再判断当前商品是否也有类似风险。')
    }
    if (completionRate >= 0.75 && disputeFreeRate >= 0.9) {
      tips.push('整体履约较稳，可以优先沟通见面地点、验货方式和交易时间。')
    }
    if (inventorySellThroughRate <= 0.25 && (summary.saleListingCount ?? 0) >= 4) {
      tips.push('历史出售消化偏慢，若价格偏高，建议先比价再继续沟通。')
    }
  }

  if (tips.length === 0) {
    tips.push(perspective === 'owner'
      ? '没有明显异常项，建议继续稳定回复、按约交易并鼓励真实评价沉淀。'
      : '没有明显异常项，建议结合商品详情、即时沟通和线下验货一起判断。')
  }

  return tips.slice(0, 3)
}

export default function ReputationPanel({
  reputation,
  rating,
  ratingCount,
  eyebrow = '信誉画像',
  title = '交易信誉',
  description = '综合评分之外，再看交易稳定性和评价维度。',
  className = '',
  perspective = 'viewer',
}) {
  const summary = reputation ?? {}
  const overallRating = typeof rating === 'number' ? rating : summary.rating
  const overallRatingCount = typeof ratingCount === 'number' ? ratingCount : summary.ratingCount
  const classNames = ['panel inset profile-summary', className].filter(Boolean).join(' ')
  const profileLevel = summary.profileLevel || '画像形成中'
  const evidenceLevel = evidenceLabel(summary.evidenceLevel)
  const trustScore = Number.isFinite(summary.trustScore) ? summary.trustScore : 0
  const tone = profileTone(profileLevel)
  const aiEnhanced = Boolean(summary.aiEnhanced)
  const aiModel = typeof summary.aiModel === 'string' ? summary.aiModel : ''
  const strengths = Array.isArray(summary.strengths) ? summary.strengths : []
  const watchouts = Array.isArray(summary.watchouts) ? summary.watchouts : []
  const usageTips = buildUsageTips(summary, perspective)
  const sampleItems = [
    `评价样本 ${overallRatingCount ?? 0} 条`,
    `卖家订单 ${summary.sellerOrderCount ?? 0} 单`,
    `历史发布 ${summary.publishedProductCount ?? 0} 条`,
  ]
  const quickMetrics = [
    {
      label: '正向评价率',
      value: formatPercent(summary.positiveReviewRate ?? 0),
      note: `4 分及以上 ${summary.positiveReviewCount ?? 0} 条`,
      tone: metricTone(summary.positiveReviewRate ?? 0),
    },
    {
      label: '履约完成率',
      value: formatPercent(summary.completionRate ?? 0),
      note: `完成 ${summary.completedTradeCount ?? 0} / 相关订单 ${summary.sellerOrderCount ?? 0}`,
      tone: metricTone(summary.completionRate ?? 0),
    },
    {
      label: '纠纷安全度',
      value: formatPercent(summary.disputeFreeRate ?? 1),
      note: `成立举报 ${summary.approvedReportedProductCount ?? 0} / 发布 ${summary.publishedProductCount ?? 0}`,
      tone: metricTone(summary.disputeFreeRate ?? 1),
    },
  ]
  const detailGroups = [
    {
      title: '评价反馈',
      items: [
        {
          label: '综合评分',
          value: formatRatingValue(overallRating),
          note: formatRatingCount(overallRatingCount),
        },
        ...dimensionItems.map(([label, key]) => ({
          label,
          value: formatRatingValue(summary[key]),
          note: overallRatingCount > 0 ? '来自已完成交易评价' : '暂无维度评价',
        })),
        {
          label: '低分评价率',
          value: formatPercent(summary.lowRatingReviewRate ?? 0),
          note: `2 分及以下 ${summary.lowRatingReviewCount ?? 0} 条`,
        },
      ],
    },
    {
      title: '履约记录',
      items: [
        {
          label: '成交完成数',
          value: `${summary.completedTradeCount ?? 0}`,
          note: `交易相关订单 ${summary.sellerOrderCount ?? 0}`,
        },
        {
          label: '完成率',
          value: formatPercent(summary.completionRate ?? 0),
          note: '用于衡量交易闭环是否稳定',
        },
        {
          label: '取消率',
          value: formatPercent(summary.cancellationRate ?? 0),
          note: `已取消 ${summary.cancelledOrderCount ?? 0} 单`,
        },
      ],
    },
    {
      title: '经营情况',
      items: [
        {
          label: '挂牌结构',
          value: `${summary.saleListingCount ?? 0} / ${summary.wantedListingCount ?? 0}`,
          note: '出售 / 求购',
        },
        {
          label: '在售 / 售罄',
          value: `${summary.onSaleProductCount ?? 0} / ${summary.soldOutProductCount ?? 0}`,
          note: '当前商品状态分布',
        },
        {
          label: '出售消化率',
          value: formatPercent(summary.inventorySellThroughRate ?? 0),
          note: `累计已售 ${summary.totalSoldQuantity ?? 0} / 总挂售 ${summary.totalSaleQuantity ?? 0}`,
        },
      ],
    },
  ]
  const detailFooter = perspective === 'owner'
    ? '这张画像会展示给潜在买家，数据来自评价、订单、商品发布和举报处理结果。'
    : '画像依据来自评价、订单、商品发布和举报处理结果，AI 不单独维护信誉状态。'

  return (
    <section className={classNames}>
      <div className="section-header section-header-wrap">
        <div>
          <p className="eyebrow">{eyebrow}</p>
          <h2>{title}</h2>
          <p className="panel-copy">{description}</p>
        </div>
        <div className="summary-strip compact-summary-strip">
          <span>综合评分 {formatRatingValue(overallRating)}</span>
          <span>{formatRatingCount(overallRatingCount)}</span>
        </div>
      </div>

      <div className="reputation-hero">
        <div className={`reputation-hero-copy reputation-hero-copy-${tone}`}>
          <div className="reputation-hero-head">
            <span className={`reputation-level-badge reputation-level-badge-${tone}`}>{profileLevel}</span>
            <span className="reputation-evidence-badge">{evidenceLevel}</span>
            {aiEnhanced && <span className="reputation-evidence-badge" title={aiModel ? `由 ${aiModel} 辅助生成解读` : '由 AI 辅助生成解读'}>AI 辅助解读</span>}
          </div>
          <strong>{trustBand(trustScore)}</strong>
          <p>{summary.summaryText || '当前会综合评价、订单、挂牌和举报结果来判断卖家的交易稳定性。'}</p>
          <div className="reputation-sample-strip">
            {sampleItems.map((item) => (
              <span key={item}>{item}</span>
            ))}
          </div>
        </div>
        <div className="reputation-hero-metrics">
          <div className={`reputation-score-card reputation-score-card-${tone}`}>
            <span>信誉分</span>
            <strong>{trustScore}</strong>
            <small>{trustBand(trustScore)} · 100 分制参考值</small>
            <div aria-hidden="true" className="reputation-score-meter">
              <div className={`reputation-score-meter-fill reputation-score-meter-fill-${tone}`} style={{ width: `${Math.min(Math.max(trustScore, 0), 100)}%` }} />
            </div>
          </div>
          <div>
            <span>证据等级</span>
            <strong>{evidenceLevel}</strong>
            <small>由评价、订单和历史发布样本共同决定</small>
          </div>
        </div>
      </div>

      <div className="reputation-action-card">
        <div>
          <p className="eyebrow">{perspective === 'owner' ? '维护建议' : '使用建议'}</p>
          <h3>{perspective === 'owner' ? '买家会先看这些信号' : '先这样看这张画像更稳'}</h3>
        </div>
        <div className="reputation-action-list">
          {usageTips.map((item, index) => (
            <p key={`tip-${index}`}>{item}</p>
          ))}
        </div>
      </div>

      <div className="reputation-metric-grid">
        {quickMetrics.map((item) => (
          <div className={`reputation-metric-card reputation-metric-card-${item.tone}`} key={item.label}>
            <span>{item.label}</span>
            <strong>{item.value}</strong>
            <small>{item.note}</small>
          </div>
        ))}
      </div>

      {(strengths.length > 0 || watchouts.length > 0) && (
        <div className="reputation-insight-grid">
          <div className="reputation-insight-card">
            <p className="eyebrow">优势信号</p>
            <div className="reputation-insight-list">
              {strengths.length > 0 ? strengths.map((item, index) => <p key={`strength-${index}`}>{item}</p>) : <p>当前还没有足够强的正向信号。</p>}
            </div>
          </div>

          <div className="reputation-insight-card warning">
            <p className="eyebrow">关注点</p>
            <div className="reputation-insight-list">
              {watchouts.length > 0 ? watchouts.map((item, index) => <p key={`watchout-${index}`}>{item}</p>) : <p>当前没有明显需要单独提示的风险信号。</p>}
            </div>
          </div>
        </div>
      )}

      <details className="reputation-details">
        <summary>查看详细指标与画像依据</summary>
        <div className="reputation-detail-groups">
          {detailGroups.map((group) => (
            <section className="reputation-detail-group" key={group.title}>
              <h3>{group.title}</h3>
              <div className="reputation-detail-grid">
                {group.items.map((item) => (
                  <div key={item.label}>
                    <span>{item.label}</span>
                    <strong>{item.value}</strong>
                    <small>{item.note}</small>
                  </div>
                ))}
              </div>
            </section>
          ))}
        </div>
        <p className="reputation-footnote">{detailFooter}</p>
      </details>
    </section>
  )
}

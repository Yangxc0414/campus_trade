import { Link } from 'react-router-dom'
import ProductImage from './ProductImage'
import { formatDate, formatPrice, formatRatingText, isWantedListingType, listingTypeLabel, statusClass } from '../lib/format'

export default function ProductCard({ product, allowImage = true }) {
  const isWanted = isWantedListingType(product.listingType)
  const fallbackTitle = isWanted ? '求购信息' : '校园闲置'
  const quantityText = product.singleItem
    ? isWanted ? '单件求购' : '单件商品'
    : isWanted ? `求购 ${product.totalQuantity} 件` : `剩余 ${product.availableQuantity} / ${product.totalQuantity} 件`

  return (
    <article className="product-card">
      <div className="product-image-wrap">
        {product.hasImage && allowImage ? (
          <ProductImage
            alt={product.productName}
            className="product-image"
            fallback={
              <div className="image-fallback">
                <span>{product.categoryName}</span>
                <strong>{fallbackTitle}</strong>
              </div>
            }
            productId={product.productId}
          />
        ) : (
          <div className="image-fallback">
            <span>{product.categoryName}</span>
            <strong>{fallbackTitle}</strong>
          </div>
        )}
        <span className={`summary-pill product-listing-pill product-listing-pill-${product.listingType?.toLowerCase() || 'sale'}`}>
          {listingTypeLabel(product.listingType)}
        </span>
        <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
      </div>

      <div className="product-card-body">
        <div className="product-meta">
          <span>{product.categoryName}</span>
          <span>{formatDate(product.createTime)}</span>
        </div>
        <div className="product-card-heading">
          <h3>{product.productName}</h3>
          <p>{product.description || (isWanted ? '发布者暂未补充求购说明' : '暂无商品描述')}</p>
        </div>
        <div className="product-card-footer">
          <div className="product-price-block">
            <strong>{formatPrice(product.price)}</strong>
            <small>{isWanted ? '期望价' : '价格'}</small>
            <small>
              发布者 {product.sellerName} · {formatRatingText(product.sellerRating, product.sellerRatingCount, '历史评分')}
            </small>
            <small>
              {quantityText}
              {!isWanted && product.reservedQuantity > 0 ? ` · 锁定 ${product.reservedQuantity} 件` : ''}
            </small>
          </div>
          <Link className="primary-link" to={`/products/${product.productId}`}>
            查看详情
          </Link>
        </div>
      </div>
    </article>
  )
}

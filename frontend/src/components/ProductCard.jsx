import { Link } from 'react-router-dom'
import { imageUrl } from '../api/client'
import { formatDate, formatPrice, statusClass } from '../lib/format'

export default function ProductCard({ product, allowImage = true }) {
  return (
    <article className="product-card">
      <div className="product-image-wrap">
        {product.hasImage && allowImage ? (
          <img className="product-image" src={imageUrl(product.productId)} alt={product.productName} />
        ) : (
          <div className="image-fallback">
            <span>{product.categoryName}</span>
            <strong>{product.productName.slice(0, 2)}</strong>
          </div>
        )}
        <span className={`status-pill ${statusClass(product.status)}`}>{product.status}</span>
      </div>

      <div className="product-card-body">
        <div className="product-meta">
          <span>{product.categoryName}</span>
          <span>{formatDate(product.createTime)}</span>
        </div>
        <div className="product-card-heading">
          <h3>{product.productName}</h3>
          <p>{product.description || '暂无商品描述'}</p>
        </div>
        <div className="product-card-footer">
          <div className="product-price-block">
            <strong>{formatPrice(product.price)}</strong>
            <small>
              {product.sellerName} · 评分 {product.sellerRating?.toFixed?.(1) ?? product.sellerRating}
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

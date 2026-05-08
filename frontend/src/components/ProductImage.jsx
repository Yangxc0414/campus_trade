import { useEffect, useState } from 'react'
import { request } from '../api/client'

export default function ProductImage({ productId, alt, className, fallback = null }) {
  const [imageState, setImageState] = useState({ productId: null, status: 'loading', src: '' })

  useEffect(() => {
    let active = true
    let objectUrl = ''

    request(`/products/${productId}/image`, { responseType: 'blob' })
      .then((blob) => {
        objectUrl = URL.createObjectURL(blob)
        if (!active) {
          URL.revokeObjectURL(objectUrl)
          return
        }
        setImageState({ productId, status: 'ready', src: objectUrl })
      })
      .catch(() => {
        if (!active) {
          return
        }
        setImageState({ productId, status: 'error', src: '' })
      })

    return () => {
      active = false
      if (objectUrl) {
        URL.revokeObjectURL(objectUrl)
      }
    }
  }, [productId])

  if (imageState.productId !== productId || imageState.status !== 'ready' || !imageState.src) {
    return fallback
  }

  return <img alt={alt} className={className} src={imageState.src} />
}

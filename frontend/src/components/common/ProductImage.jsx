import { memo, useEffect, useId, useState } from 'react'
import { categoryMeta } from '@/utils/categoryMeta'
import styles from './ProductImage.module.css'

const SLOW_IMAGE_MS = 5000

function ProductImage({ name, imageUrl, category, size = 'md', className = '' }) {
  const [state, setState] = useState({ url: imageUrl, status: 'loading' })
  const status = state.url === imageUrl ? state.status : 'loading'
  const gradientId = `ph${useId().replace(/[^a-zA-Z0-9_-]/g, '')}`
  const meta = categoryMeta(category)
  const Icon = meta.icon

  useEffect(() => {
    if (!imageUrl) return undefined
    const timer = setTimeout(() => {
      setState((s) => (s.url === imageUrl && s.status !== 'loading' ? s : { url: imageUrl, status: 'slow' }))
    }, SLOW_IMAGE_MS)
    return () => clearTimeout(timer)
  }, [imageUrl])

  const hasImage = Boolean(imageUrl) && status !== 'failed'
  const showPlaceholder = !hasImage || status === 'slow'
  const letter = (name ?? '?').trim().charAt(0).toUpperCase() || '?'

  return (
    <div
      className={[
        styles.frame,
        styles[size],
        showPlaceholder ? styles.placeholder : '',
        hasImage && status === 'loading' ? styles.loading : '',
        className,
      ].join(' ')}
      style={showPlaceholder ? { '--ph-bg': meta.bg, '--ph-fg': meta.fg } : undefined}
      role={hasImage ? undefined : 'img'}
      aria-label={hasImage ? undefined : name}
    >
      {showPlaceholder && (
        <>
          <svg viewBox="0 0 200 200" preserveAspectRatio="xMidYMid slice" className={styles.svg} aria-hidden="true">
            <defs>
              <radialGradient id={gradientId} cx="78%" cy="18%" r="75%">
                <stop offset="0" stopColor="#fff" stopOpacity="0.85" />
                <stop offset="1" stopColor="#fff" stopOpacity="0" />
              </radialGradient>
            </defs>
            <rect width="200" height="200" fill="var(--ph-bg)" />
            <rect width="200" height="200" fill={`url(#${gradientId})`} />
            <circle cx="168" cy="176" r="62" fill="var(--ph-fg)" opacity="0.07" />
            <circle cx="22" cy="24" r="34" fill="var(--ph-fg)" opacity="0.05" />
            <text
              x="100"
              y="104"
              textAnchor="middle"
              dominantBaseline="middle"
              className={styles.letter}
              fill="var(--ph-fg)"
            >
              {letter}
            </text>
          </svg>
          <Icon className={styles.icon} strokeWidth={1.75} aria-hidden="true" />
        </>
      )}
      {hasImage && (
        <img
          src={imageUrl}
          alt={name}
          loading="lazy"
          decoding="async"
          referrerPolicy="no-referrer"
          className={`${styles.img} ${status === 'loaded' ? styles.imgLoaded : ''}`}
          onLoad={() => setState({ url: imageUrl, status: 'loaded' })}
          onError={() => setState({ url: imageUrl, status: 'failed' })}
        />
      )}
    </div>
  )
}

export default memo(ProductImage)

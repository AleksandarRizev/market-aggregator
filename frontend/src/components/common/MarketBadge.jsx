import { memo } from 'react'
import styles from './MarketBadge.module.css'

function readableText(hex) {
  const value = (hex ?? '#1b4332').replace('#', '')
  const r = parseInt(value.slice(0, 2), 16)
  const g = parseInt(value.slice(2, 4), 16)
  const b = parseInt(value.slice(4, 6), 16)
  const luminance = (0.299 * r + 0.587 * g + 0.114 * b) / 255
  return luminance > 0.62 ? '#16241c' : '#ffffff'
}

export const MarketMark = memo(function MarketMark({ market, size = 28 }) {
  if (!market) return null
  if (market.logoUrl) {
    return <img src={market.logoUrl} alt={market.name} width={size} height={size} className={styles.logo} />
  }
  const color = market.brandColor ?? '#1b4332'
  return (
    <span
      className={styles.mark}
      style={{ width: size, height: size, background: color, color: readableText(color), fontSize: size * 0.46 }}
      aria-hidden="true"
    >
      {market.name?.charAt(0)}
    </span>
  )
})

function MarketBadge({ market, variant = 'dot', size }) {
  if (!market) return null
  return (
    <span className={styles.badge}>
      {variant === 'mark' ? (
        <MarketMark market={market} size={size ?? 22} />
      ) : (
        <span className={styles.dot} style={{ background: market.brandColor }} aria-hidden="true" />
      )}
      <span className={styles.name}>{market.name}</span>
    </span>
  )
}

export default memo(MarketBadge)

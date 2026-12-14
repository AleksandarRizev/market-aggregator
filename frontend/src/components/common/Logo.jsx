import { Link } from 'react-router-dom'
import styles from './Logo.module.css'

export function LogoMark({ size = 36 }) {
  const rays = [0, 45, 90, 135, 180, 225, 270, 315]
  return (
    <svg width={size} height={size} viewBox="0 0 64 64" aria-hidden="true" className={styles.mark}>
      <rect width="64" height="64" rx="17" fill="var(--logo-bg, #1b4332)" />
      <g transform="translate(32 32)" fill="#f59e0b">
        {rays.map((angle) => (
          <path key={angle} d="M0-23 3.4-10h-6.8z" transform={`rotate(${angle})`} />
        ))}
        <circle r="8.5" />
      </g>
    </svg>
  )
}

export default function Logo({ inverted = false, compact = false }) {
  return (
    <Link to="/" className={`${styles.logo} ${inverted ? styles.inverted : ''}`} aria-label="PazarMK - почетна">
      <LogoMark />
      {!compact && (
        <span className={styles.word}>
          Pazar<span className={styles.mk}>MK</span>
        </span>
      )}
    </Link>
  )
}

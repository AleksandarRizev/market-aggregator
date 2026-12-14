import { CircleAlert, PackageOpen, RefreshCw } from 'lucide-react'
import styles from './Feedback.module.css'

export function Skeleton({ width = '100%', height = 16, radius = 8, className = '', style }) {
  return <span className={`${styles.skeleton} ${className}`} style={{ width, height, borderRadius: radius, ...style }} />
}

export function EmptyState({ icon: Icon = PackageOpen, title, description, action, compact = false }) {
  return (
    <div className={`${styles.empty} ${compact ? styles.compact : ''}`}>
      <div className={styles.emptyIcon}>
        <Icon size={26} strokeWidth={1.75} />
      </div>
      <h3 className={styles.emptyTitle}>{title}</h3>
      {description && <p className={styles.emptyText}>{description}</p>}
      {action && <div className={styles.emptyAction}>{action}</div>}
    </div>
  )
}

export function ErrorState({ title = 'Податоците не можат да се вчитаат', message, onRetry }) {
  return (
    <div className={`${styles.empty} ${styles.error}`} role="alert">
      <div className={styles.emptyIcon}>
        <CircleAlert size={26} strokeWidth={1.75} />
      </div>
      <h3 className={styles.emptyTitle}>{title}</h3>
      {message && <p className={styles.emptyText}>{message}</p>}
      {onRetry && (
        <button type="button" className="btn btn-outline btn-sm" onClick={onRetry}>
          <RefreshCw size={15} /> Обиди се повторно
        </button>
      )}
    </div>
  )
}

export function Spinner({ size = 18 }) {
  return <span className={styles.spinner} style={{ width: size, height: size }} aria-label="Се вчитува" />
}

export function PageLoader() {
  return (
    <div className={styles.pageLoader}>
      <Spinner size={28} />
    </div>
  )
}

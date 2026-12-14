import { ChevronRight, House } from 'lucide-react'
import { Link } from 'react-router-dom'
import styles from './PageHeader.module.css'

export function Breadcrumbs({ items }) {
  return (
    <nav aria-label="Патека" className={styles.crumbs}>
      <Link to="/" aria-label="Почетна">
        <House size={15} />
      </Link>
      {items.map((item, i) => (
        <span key={`${item.label}-${i}`} className={styles.crumb}>
          <ChevronRight size={14} className={styles.sep} />
          {item.to && i < items.length - 1 ? <Link to={item.to}>{item.label}</Link> : <span aria-current="page">{item.label}</span>}
        </span>
      ))}
    </nav>
  )
}

export default function PageHeader({ breadcrumbs, title, description, icon, aside, children }) {
  return (
    <header className={styles.header}>
      {breadcrumbs && <Breadcrumbs items={breadcrumbs} />}
      <div className={styles.row}>
        <div className={styles.titleWrap}>
          {icon}
          <div>
            <h1 className={styles.title}>{title}</h1>
            {description && <p className={styles.description}>{description}</p>}
          </div>
        </div>
        {aside}
      </div>
      {children}
    </header>
  )
}

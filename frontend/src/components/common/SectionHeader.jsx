import { ArrowRight } from 'lucide-react'
import { Link } from 'react-router-dom'
import styles from './SectionHeader.module.css'

export default function SectionHeader({ eyebrow, title, description, to, linkLabel = 'Види ги сите', icon: Icon }) {
  return (
    <div className={styles.header}>
      <div>
        {eyebrow && <p className="eyebrow">{eyebrow}</p>}
        <h2 className={styles.title}>
          {Icon && (
            <span className={styles.icon}>
              <Icon size={20} />
            </span>
          )}
          {title}
        </h2>
        {description && <p className={styles.description}>{description}</p>}
      </div>
      {to && (
        <Link to={to} className={styles.link}>
          {linkLabel} <ArrowRight size={16} />
        </Link>
      )}
    </div>
  )
}

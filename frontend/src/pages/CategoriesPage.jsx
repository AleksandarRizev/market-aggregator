import { ArrowRight, ChevronDown, ChevronRight } from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { ErrorState, Skeleton } from '@/components/common/Feedback'
import PageHeader from '@/components/common/PageHeader'
import { useCategories } from '@/hooks/useCatalog'
import { categoryMeta } from '@/utils/categoryMeta'
import { countLabel, formatNumber, plural } from '@/utils/format'
import styles from './CategoriesPage.module.css'

const VISIBLE_SUBCATEGORIES = 5

function CategoryCard({ category }) {
  const [expanded, setExpanded] = useState(false)
  const meta = categoryMeta(category.slug)
  const Icon = meta.icon
  const subs = category.children
    .filter((sub) => sub.productCount > 0)
    .sort((a, b) => b.productCount - a.productCount)
  const hiddenCount = subs.length - VISIBLE_SUBCATEGORIES
  const shown = expanded ? subs : subs.slice(0, VISIBLE_SUBCATEGORIES)
  const listId = `subcategories-${category.id}`

  return (
    <section className={styles.card}>
      <Link to={`/categories/${category.slug}`} className={styles.head} style={{ '--c-bg': meta.bg, '--c-fg': meta.fg }}>
        <span className={styles.icon}>
          <Icon size={24} strokeWidth={1.8} />
        </span>
        <span className={styles.title}>
          <strong title={category.name}>{category.name}</strong>
          <small>{countLabel(category.productCount, 'производ', 'производи')}</small>
        </span>
        <ChevronRight size={18} className={styles.chevron} />
      </Link>

      <ul id={listId} className={styles.subs}>
        {shown.map((sub) => (
          <li key={sub.id}>
            <Link to={`/categories/${sub.slug}`}>
              <span className={styles.subName} title={sub.name}>
                {sub.name}
              </span>
              <span className={styles.count}>{formatNumber(sub.productCount)}</span>
            </Link>
          </li>
        ))}
      </ul>

      {hiddenCount > 0 ? (
        <button
          type="button"
          className={styles.footer}
          onClick={() => setExpanded((e) => !e)}
          aria-expanded={expanded}
          aria-controls={listId}
        >
          {expanded ? 'Прикажи помалку' : `Уште ${hiddenCount} ${plural(hiddenCount, 'подкатегорија', 'подкатегории')}`}
          <ChevronDown size={16} className={expanded ? styles.flipped : undefined} />
        </button>
      ) : (
        <Link to={`/categories/${category.slug}`} className={styles.footer}>
          Сите производи <ArrowRight size={15} />
        </Link>
      )}
    </section>
  )
}

export default function CategoriesPage() {
  const { data, isLoading, isError, refetch } = useCategories()

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Категории' }]}
        title="Сите категории"
        description="Производите од сите маркети се распоредени во заеднички категории, за полесна споредба."
      />
      {isError && <ErrorState onRetry={refetch} />}
      <div className={styles.grid}>
        {isLoading && Array.from({ length: 8 }, (_, i) => <Skeleton key={i} height={348} radius={20} />)}
        {data?.map((c) => (
          <CategoryCard key={c.id} category={c} />
        ))}
      </div>
    </div>
  )
}

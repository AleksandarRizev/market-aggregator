import { useMemo } from 'react'
import { Link, useParams } from 'react-router-dom'
import { fetchCategoryProducts } from '@/api/categories'
import { ErrorState } from '@/components/common/Feedback'
import PageHeader from '@/components/common/PageHeader'
import ProductListing from '@/components/listing/ProductListing'
import { useCategories } from '@/hooks/useCatalog'
import { useListingParams } from '@/hooks/useListingParams'
import { categoryMeta } from '@/utils/categoryMeta'
import { countLabel, formatNumber } from '@/utils/format'
import styles from './CategoryPage.module.css'

function findCategory(tree, slug) {
  for (const root of tree ?? []) {
    if (root.slug === slug) return { category: root, parent: null }
    const child = root.children.find((c) => c.slug === slug)
    if (child) return { category: child, parent: root }
  }
  return null
}

export default function CategoryPage() {
  const { slug } = useParams()
  const { data: tree, isLoading, isError, refetch } = useCategories()
  const listing = useListingParams()
  const found = useMemo(() => findCategory(tree, slug), [tree, slug])

  if (isError) {
    return (
      <div className="container page">
        <ErrorState onRetry={refetch} />
      </div>
    )
  }

  const category = found?.category
  const parent = found?.parent
  const root = parent ?? category
  const meta = categoryMeta(root?.slug)
  const Icon = meta.icon

  const breadcrumbs = [{ label: 'Категории', to: '/categories' }]
  if (parent) breadcrumbs.push({ label: parent.name, to: `/categories/${parent.slug}` })
  if (category) breadcrumbs.push({ label: category.name })

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={breadcrumbs}
        title={category?.name ?? (isLoading ? ' ' : 'Категорија')}
        description={category ? countLabel(category.productCount, 'производ', 'производи') + ' во оваа категорија' : null}
        icon={
          <span className={styles.icon} style={{ background: meta.bg, color: meta.fg }}>
            <Icon size={28} strokeWidth={1.8} />
          </span>
        }
      >
        {root && (
          <div className={styles.chips} role="list">
            <Link
              to={`/categories/${root.slug}`}
              className={`${styles.chip} ${!parent ? styles.chipActive : ''}`}
              role="listitem"
            >
              Сите <span>{formatNumber(root.productCount)}</span>
            </Link>
            {root.children
              .filter((c) => c.productCount > 0)
              .map((c) => (
                <Link
                  key={c.id}
                  to={`/categories/${c.slug}`}
                  className={`${styles.chip} ${c.slug === slug ? styles.chipActive : ''}`}
                  role="listitem"
                >
                  {c.name} <span>{formatNumber(c.productCount)}</span>
                </Link>
              ))}
          </div>
        )}
      </PageHeader>

      <ProductListing
        queryKey={['category', slug]}
        fetchPage={(params) => fetchCategoryProducts(slug, params)}
        listing={listing}
        facetParams={{ category: slug }}
      />
    </div>
  )
}

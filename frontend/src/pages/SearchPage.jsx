import { Search, SearchX, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { fetchProducts, searchProducts } from '@/api/products'
import { EmptyState } from '@/components/common/Feedback'
import PageHeader from '@/components/common/PageHeader'
import ProductListing from '@/components/listing/ProductListing'
import { SEARCH_SORT_OPTIONS as SEARCH_SORTS, SORT_OPTIONS } from '@/components/listing/sortOptions'
import { useDebounce } from '@/hooks/useDebounce'
import { useListingParams } from '@/hooks/useListingParams'
import styles from './SearchPage.module.css'

export default function SearchPage() {
  const listing = useListingParams()
  const { params, setParam } = listing
  const [text, setText] = useState(params.q)
  const [syncedQuery, setSyncedQuery] = useState(params.q)
  const debounced = useDebounce(text, 300)

  if (syncedQuery !== params.q) {
    setSyncedQuery(params.q)
    if (text.trim() !== params.q) setText(params.q)
  }

  useEffect(() => {
    if (debounced.trim() !== params.q) setParam('q', debounced.trim())
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [debounced])

  const hasQuery = params.q.length > 0

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Пребарување' }]}
        title={hasQuery ? `Резултати за „${params.q}“` : 'Сите производи'}
        description={hasQuery ? null : 'Пребарувајте и филтрирајте низ сите производи од сите маркети.'}
      >
        <div className={styles.searchBox}>
          <Search size={20} className={styles.icon} />
          <input
            className={styles.input}
            value={text}
            onChange={(e) => setText(e.target.value)}
            placeholder="Пребарајте производ, бренд или категорија..."
            aria-label="Пребарување"
            autoFocus={!hasQuery}
          />
          {text && (
            <button type="button" className={styles.clear} onClick={() => setText('')} aria-label="Избриши">
              <X size={18} />
            </button>
          )}
        </div>
        <p className={styles.tip}>Совет: можете да пишувате и на латиница, на пр. „mleko“ или „kafe“.</p>
      </PageHeader>

      <ProductListing
        queryKey={['search']}
        fetchPage={hasQuery ? searchProducts : fetchProducts}
        listing={listing}
        showCategoryFilter
        defaultSort={hasQuery ? 'relevance' : 'popular'}
        sortOptions={hasQuery ? SEARCH_SORTS : SORT_OPTIONS}
        empty={
          <EmptyState
            icon={SearchX}
            title={hasQuery ? `Нема резултати за „${params.q}“` : 'Нема производи'}
            description="Проверете го правописот, пробајте пократок збор или отстранете ги филтрите."
          />
        }
      />
    </div>
  )
}

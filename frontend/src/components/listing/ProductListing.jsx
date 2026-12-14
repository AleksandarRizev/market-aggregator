import { useInfiniteQuery, useQuery } from '@tanstack/react-query'
import { SearchX, SlidersHorizontal } from 'lucide-react'
import { useEffect, useMemo, useRef, useState } from 'react'
import { fetchMarketFacets } from '@/api/products'
import { EmptyState, ErrorState, Spinner } from '@/components/common/Feedback'
import ProductGrid from '@/components/product/ProductGrid'
import { countLabel } from '@/utils/format'
import FilterSidebar from './FilterSidebar'
import { SORT_OPTIONS } from './sortOptions'
import styles from './ProductListing.module.css'

const PAGE_SIZE = 24

export default function ProductListing({
  queryKey,
  fetchPage,
  listing,
  extraParams = {},
  defaultSort = 'popular',
  sortOptions = SORT_OPTIONS,
  showCategoryFilter = false,
  lockedMarket = null,
  hidePromo = false,
  facetParams,
  toolbarStart,
  empty,
}) {
  const { params, setParam, activeCount } = listing
  const [filtersOpen, setFiltersOpen] = useState(false)
  const sentinelRef = useRef(null)

  const requestParams = useMemo(
    () => ({
      q: params.q || undefined,
      search: params.q || undefined,
      category: params.category || undefined,
      market: params.market || undefined,
      minPrice: params.minPrice || undefined,
      maxPrice: params.maxPrice || undefined,
      promo: params.promo || undefined,
      allMarkets: params.allMarkets || undefined,
      sort: params.sort || defaultSort,
      ...extraParams,
    }),
    [params, defaultSort, extraParams],
  )

  const facetRequest = {
    category: requestParams.category,
    search: requestParams.search,
    minPrice: requestParams.minPrice,
    maxPrice: requestParams.maxPrice,
    promo: requestParams.promo,
    allMarkets: requestParams.allMarkets,
    ...facetParams,
  }
  const facets = useQuery({
    queryKey: ['facets', facetRequest],
    queryFn: () => fetchMarketFacets(facetRequest),
    enabled: !lockedMarket,
    staleTime: 60_000,
    placeholderData: (previous) => previous,
  })

  const query = useInfiniteQuery({
    queryKey: [...queryKey, requestParams],
    queryFn: ({ pageParam }) => fetchPage({ ...requestParams, page: pageParam, size: PAGE_SIZE }),
    initialPageParam: 0,
    getNextPageParam: (last) => (last.last ? undefined : last.page + 1),
    placeholderData: (previous) => previous,
  })

  const products = useMemo(() => query.data?.pages.flatMap((p) => p.content) ?? [], [query.data])
  const total = query.data?.pages[0]?.totalElements ?? 0
  const { hasNextPage, isFetchingNextPage, fetchNextPage } = query

  useEffect(() => {
    const node = sentinelRef.current
    if (!node || !hasNextPage) return undefined
    const observer = new IntersectionObserver(
      (entries) => {
        if (entries[0].isIntersecting && !isFetchingNextPage) fetchNextPage()
      },
      { rootMargin: '600px 0px' },
    )
    observer.observe(node)
    return () => observer.disconnect()
  }, [hasNextPage, isFetchingNextPage, fetchNextPage])

  useEffect(() => {
    document.body.style.overflow = filtersOpen ? 'hidden' : ''
    return () => {
      document.body.style.overflow = ''
    }
  }, [filtersOpen])

  const sidebar = (
    <FilterSidebar
      listing={listing}
      marketCounts={facets.data}
      showCategory={showCategoryFilter}
      lockedMarket={lockedMarket}
      hidePromo={hidePromo}
      onClose={filtersOpen ? () => setFiltersOpen(false) : undefined}
    />
  )

  const refreshing = query.isFetching && !query.isFetchingNextPage && !query.isLoading

  return (
    <div className={styles.layout}>
      <aside className={styles.aside}>{sidebar}</aside>

      {filtersOpen && (
        <div className={styles.drawerBackdrop} onClick={() => setFiltersOpen(false)}>
          <div className={styles.drawer} onClick={(e) => e.stopPropagation()}>
            {sidebar}
            <button type="button" className="btn btn-primary btn-block" onClick={() => setFiltersOpen(false)}>
              Прикажи {countLabel(total, 'производ', 'производи')}
            </button>
          </div>
        </div>
      )}

      <div className={styles.main}>
        <div className={styles.toolbar}>
          <div className={styles.toolbarStart}>
            {toolbarStart}
            <span className={styles.count}>
              {query.isLoading ? 'Се вчитува...' : countLabel(total, 'производ', 'производи')}
              {refreshing && <Spinner size={14} />}
            </span>
          </div>
          <div className={styles.toolbarEnd}>
            <button type="button" className={`btn btn-outline btn-sm ${styles.filterBtn}`} onClick={() => setFiltersOpen(true)}>
              <SlidersHorizontal size={16} /> Филтри {activeCount > 0 && <span className="badge badge-green">{activeCount}</span>}
            </button>
            <label className={styles.sort}>
              <span className="visually-hidden">Подреди</span>
              <select className="select" value={params.sort || defaultSort} onChange={(e) => setParam('sort', e.target.value)}>
                {sortOptions.map((o) => (
                  <option key={o.value} value={o.value}>
                    {o.label}
                  </option>
                ))}
              </select>
            </label>
          </div>
        </div>

        {query.isError ? (
          <ErrorState onRetry={() => query.refetch()} />
        ) : !query.isLoading && products.length === 0 ? (
          (empty ?? (
            <EmptyState
              icon={SearchX}
              title="Нема производи"
              description="Нема производи што одговараат на избраните филтри. Обидете се да отстраните некој филтер."
              action={
                activeCount > 0 && (
                  <button type="button" className="btn btn-outline btn-sm" onClick={() => listing.reset(['q'])}>
                    Исчисти ги филтрите
                  </button>
                )
              }
            />
          ))
        ) : (
          <div className={refreshing ? styles.dimmed : undefined}>
            <ProductGrid products={products} loading={query.isLoading || isFetchingNextPage} skeletonCount={query.isLoading ? 12 : 4} />
          </div>
        )}

        <div ref={sentinelRef} className={styles.sentinel} />
        {hasNextPage && !isFetchingNextPage && (
          <div className={styles.more}>
            <button type="button" className="btn btn-outline" onClick={() => fetchNextPage()}>
              Вчитај повеќе
            </button>
          </div>
        )}
      </div>
    </div>
  )
}

import { useQuery } from '@tanstack/react-query'
import { useParams } from 'react-router-dom'
import { fetchMarket, fetchMarketProducts } from '@/api/markets'
import { ErrorState } from '@/components/common/Feedback'
import { MarketMark } from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import ProductListing from '@/components/listing/ProductListing'
import { useListingParams } from '@/hooks/useListingParams'
import { countLabel, formatRelative } from '@/utils/format'
import styles from './MarketPage.module.css'

export default function MarketPage() {
  const { slug } = useParams()
  const listing = useListingParams()
  const { data: market, isError, refetch } = useQuery({ queryKey: ['market', slug], queryFn: () => fetchMarket(slug) })

  if (isError) {
    return (
      <div className="container page">
        <ErrorState title="Маркетот не е пронајден" onRetry={refetch} />
      </div>
    )
  }

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Маркети', to: '/markets' }, { label: market?.name ?? '' }]}
        title={market?.name ?? ' '}
        description={
          market && (
            <span className={styles.meta}>
              <span>{countLabel(market.productCount, 'производ', 'производи')}</span>
              {market.lastUpdated && <span>Ажурирано {formatRelative(market.lastUpdated)}</span>}
            </span>
          )
        }
        icon={market && <MarketMark market={market} size={60} />}
      />
      <ProductListing
        queryKey={['market-products', slug]}
        fetchPage={(params) => fetchMarketProducts(slug, params)}
        listing={listing}
        showCategoryFilter
        lockedMarket={slug}
      />
    </div>
  )
}

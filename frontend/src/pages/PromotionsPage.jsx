import { BadgePercent } from 'lucide-react'
import { fetchPromotions } from '@/api/products'
import PageHeader from '@/components/common/PageHeader'
import ProductListing from '@/components/listing/ProductListing'
import { SORT_OPTIONS } from '@/components/listing/sortOptions'
import { useListingParams } from '@/hooks/useListingParams'
import styles from './CategoryPage.module.css'

export default function PromotionsPage() {
  const listing = useListingParams()

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Акции' }]}
        title="Актуелни акции"
        description="Сите производи на попуст во маркетите, според официјалните ценовници. Акциите важат до датумот наведен кај производот."
        icon={
          <span className={styles.icon} style={{ background: 'var(--amber-100)', color: 'var(--amber-700)' }}>
            <BadgePercent size={28} strokeWidth={1.8} />
          </span>
        }
      />
      <ProductListing
        queryKey={['promotions']}
        fetchPage={fetchPromotions}
        listing={listing}
        showCategoryFilter
        hidePromo
        facetParams={{ promo: true }}
        defaultSort="discount_desc"
        sortOptions={SORT_OPTIONS}
      />
    </div>
  )
}

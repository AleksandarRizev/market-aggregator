import { Skeleton } from '@/components/common/Feedback'
import { useFavourites } from '@/hooks/useFavourites'
import ProductCard from './ProductCard'
import styles from './ProductGrid.module.css'

export function ProductCardSkeleton() {
  return (
    <div className={styles.skeletonCard} aria-hidden="true">
      <Skeleton height={0} style={{ aspectRatio: '4 / 3', height: 'auto' }} radius={14} />
      <div className={styles.skeletonBody}>
        <Skeleton width="40%" height={10} />
        <Skeleton width="90%" height={14} />
        <Skeleton width="65%" height={14} />
        <Skeleton width="45%" height={24} style={{ marginTop: 10 }} />
        <Skeleton width="100%" height={12} style={{ marginTop: 8 }} />
        <Skeleton width="100%" height={12} />
      </div>
    </div>
  )
}

export default function ProductGrid({ products, loading = false, skeletonCount = 8, columns = 'auto', fullRows = false }) {
  const { isFavourite, toggle } = useFavourites()

  return (
    <div className={`${styles.grid} ${columns === 'wide' ? styles.wide : ''} ${fullRows ? styles.rows : ''}`}>
      {products?.map((product) => (
        <ProductCard
          key={product.id}
          product={product}
          isFavourite={isFavourite(product.id)}
          onToggleFavourite={toggle}
        />
      ))}
      {loading && Array.from({ length: skeletonCount }, (_, i) => <ProductCardSkeleton key={`s${i}`} />)}
    </div>
  )
}

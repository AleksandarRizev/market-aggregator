import { useQuery } from '@tanstack/react-query'
import { Bell, Check, ChartLine, Heart, Pencil, Scale, ShoppingBasket, Store } from 'lucide-react'
import { lazy, Suspense, useState } from 'react'
import { useNavigate, useParams } from 'react-router-dom'
import { fetchProduct, fetchRelated } from '@/api/products'
import { EmptyState, ErrorState, Skeleton } from '@/components/common/Feedback'
import MarketBadge from '@/components/common/MarketBadge'
import { Breadcrumbs } from '@/components/common/PageHeader'
import ProductImage from '@/components/common/ProductImage'
import SectionHeader from '@/components/common/SectionHeader'
import AlertModal from '@/components/product/AlertModal'
import PriceComparisonTable from '@/components/product/PriceComparisonTable'
import ProductGrid from '@/components/product/ProductGrid'
import { useFavourites } from '@/hooks/useFavourites'
import { selectIsAdmin, useAuthStore } from '@/store/authStore'
import { useShoppingList } from '@/store/shoppingListStore'
import { toast } from '@/store/toastStore'
import { countLabel, formatPrice, formatRelative } from '@/utils/format'
import styles from './ProductPage.module.css'

const PriceHistoryChart = lazy(() => import('@/components/product/PriceHistoryChart'))
const ProductEditModal = lazy(() => import('@/components/admin/ProductEditModal'))

function ProductHeaderSkeleton() {
  return (
    <div className={styles.top}>
      <Skeleton height={0} radius={24} style={{ aspectRatio: '1 / 1', height: 'auto' }} />
      <div className={styles.info}>
        <Skeleton width="30%" height={14} />
        <Skeleton width="85%" height={36} />
        <Skeleton width="40%" height={16} />
        <Skeleton height={180} radius={20} style={{ marginTop: 16 }} />
      </div>
    </div>
  )
}

export default function ProductPage() {
  const { id } = useParams()
  const productId = Number(id)
  const navigate = useNavigate()
  const [alertOpen, setAlertOpen] = useState(false)
  const [editOpen, setEditOpen] = useState(false)
  const isAuthenticated = useAuthStore((s) => s.status === 'authenticated')
  const isAdmin = useAuthStore(selectIsAdmin)
  const { isFavourite, toggle } = useFavourites()
  const inList = useShoppingList((s) => s.items.some((i) => i.productId === productId))
  const addToList = useShoppingList((s) => s.add)

  const { data: product, isLoading, isError, error, refetch } = useQuery({
    queryKey: ['product', productId],
    queryFn: () => fetchProduct(productId),
  })
  const relatedQuery = useQuery({
    queryKey: ['product', productId, 'related'],
    queryFn: () => fetchRelated(productId, 10),
    enabled: !!product,
  })

  if (isError) {
    const notFound = error?.response?.status === 404
    return (
      <div className="container page">
        {notFound ? (
          <EmptyState title="Производот не постои" description="Можеби е отстранет или линкот е погрешен." />
        ) : (
          <ErrorState onRetry={refetch} />
        )}
      </div>
    )
  }

  const category = product?.category
  const breadcrumbs = [{ label: 'Категории', to: '/categories' }]
  if (category?.parent) breadcrumbs.push({ label: category.parent.name, to: `/categories/${category.parent.slug}` })
  if (category) breadcrumbs.push({ label: category.name, to: `/categories/${category.slug}` })
  breadcrumbs.push({ label: product?.name ?? '...' })

  const availableOffers = product?.offers.filter((o) => o.available) ?? []
  const cheapest = availableOffers[0]
  const savings = Number(product?.savings ?? 0)
  const savingsPct = product?.maxPrice ? Math.round((savings / Number(product.maxPrice)) * 100) : 0
  const favourite = product ? isFavourite(product.id) : false
  const lastUpdate = product?.offers.map((o) => o.lastScrapedAt).filter(Boolean).sort().at(-1)

  const openAlert = () => {
    if (!isAuthenticated) {
      toast.info('Најавете се', 'За известувања за цени потребна е најава.')
      navigate('/login', { state: { from: `/products/${productId}` } })
      return
    }
    setAlertOpen(true)
  }

  const handleAdd = () => {
    addToList(product)
    toast.success('Додадено во листата', product.name)
  }

  return (
    <div className="container page">
      <div className={styles.topBar}>
        <Breadcrumbs items={breadcrumbs} />
        {isAdmin && product && (
          <button type="button" className="btn btn-outline btn-sm" onClick={() => setEditOpen(true)}>
            <Pencil size={15} /> Уреди
          </button>
        )}
      </div>

      {isLoading ? (
        <ProductHeaderSkeleton />
      ) : (
        <div className={`${styles.top} fade-up`}>
          <div className={styles.media}>
            <ProductImage name={product.name} imageUrl={product.imageUrl} category={product.category} size="lg" />
            {product.maxDiscount ? <span className={`badge badge-discount ${styles.discount}`}>до -{product.maxDiscount}%</span> : null}
          </div>

          <div className={styles.info}>
            {category && <span className="eyebrow">{category.name}</span>}
            <h1 className={styles.name}>{product.name}</h1>
            <div className={styles.meta}>
              {product.brand && <span>Бренд: <strong>{product.brand}</strong></span>}
              {product.quantity && <span>Пакување: <strong>{product.quantity}</strong></span>}
              <span>
                <Store size={14} /> {countLabel(product.offerCount, 'маркет', 'маркети')}
              </span>
            </div>

            <div className={styles.priceCard}>
              <div className={styles.priceMain}>
                <span className={styles.priceLabel}>{product.offerCount > 1 ? 'Најниска цена' : 'Цена'}</span>
                <div className={styles.priceValue}>
                  <strong className="tabular">{formatPrice(product.minPrice, { suffix: false })}</strong>
                  <span>ден.</span>
                </div>
                {cheapest && (
                  <span className={styles.priceWhere}>
                    во <MarketBadge market={cheapest.market} />
                  </span>
                )}
              </div>
              {product.offerCount > 1 && savings > 0 ? (
                <div className={styles.saving}>
                  <Scale size={20} />
                  <div>
                    <strong className="tabular">
                      Заштедете до {formatPrice(savings)} ({savingsPct}%)
                    </strong>
                    <span>
                      Најскапо: {formatPrice(product.maxPrice)} во {availableOffers.at(-1)?.market.name}
                    </span>
                  </div>
                </div>
              ) : product.offerCount > 1 ? (
                <div className={styles.saving}>
                  <Scale size={20} />
                  <div>
                    <strong>Иста цена во сите маркети</strong>
                  </div>
                </div>
              ) : null}

              <div className={styles.actions}>
                <button type="button" className={`btn btn-lg ${inList ? 'btn-primary' : 'btn-accent'}`} onClick={handleAdd}>
                  {inList ? <Check size={19} /> : <ShoppingBasket size={19} />}
                  {inList ? 'Во листата (+1)' : 'Додади во листа'}
                </button>
                <button
                  type="button"
                  className={`btn btn-lg btn-outline ${favourite ? styles.favActive : ''}`}
                  onClick={() => toggle(product)}
                  aria-pressed={favourite}
                >
                  <Heart size={19} /> {favourite ? 'Омилен' : 'Омилени'}
                </button>
                <button type="button" className="btn btn-lg btn-outline" onClick={openAlert}>
                  <Bell size={19} /> Известување
                </button>
              </div>
              {lastUpdate && <p className={styles.updated}>Цените се ажурирани {formatRelative(lastUpdate)}</p>}
            </div>
            {product.description && <p className={styles.description}>{product.description}</p>}
          </div>
        </div>
      )}

      <section className="section">
        <SectionHeader icon={Scale} title="Споредба на цени" description="Цената на овој производ во секој маркет." />
        <PriceComparisonTable productId={productId} />
      </section>

      <section className="section">
        <SectionHeader icon={ChartLine} title="Историја на цени" description="Како се менувала цената по маркети." />
        <Suspense fallback={<Skeleton height={380} radius={20} />}>
          <PriceHistoryChart productId={productId} />
        </Suspense>
      </section>

      {relatedQuery.data?.length > 0 && (
        <section className="section">
          <SectionHeader
            title="Слични производи"
            to={category ? `/categories/${category.slug}` : undefined}
            linkLabel={category ? `Сè од ${category.name}` : undefined}
          />
          <ProductGrid products={relatedQuery.data} fullRows />
        </section>
      )}

      {product && alertOpen && (
        <AlertModal open={alertOpen} onClose={() => setAlertOpen(false)} product={product} offers={product.offers} />
      )}

      {isAdmin && editOpen && (
        <Suspense fallback={null}>
          <ProductEditModal productId={productId} onClose={() => setEditOpen(false)} />
        </Suspense>
      )}
    </div>
  )
}

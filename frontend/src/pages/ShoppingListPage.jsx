import { useQuery } from '@tanstack/react-query'
import { Crown, Minus, Plus, ShoppingBasket, Sparkles, Trash, TriangleAlert } from 'lucide-react'
import { useMemo } from 'react'
import { Link } from 'react-router-dom'
import { compareBasket } from '@/api/basket'
import { EmptyState, ErrorState, Skeleton, Spinner } from '@/components/common/Feedback'
import MarketBadge, { MarketMark } from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import ProductImage from '@/components/common/ProductImage'
import { useShoppingList } from '@/store/shoppingListStore'
import { countLabel, formatPrice } from '@/utils/format'
import styles from './ShoppingListPage.module.css'

function QuantityStepper({ value, onChange }) {
  return (
    <div className={styles.stepper}>
      <button type="button" onClick={() => onChange(value - 1)} disabled={value <= 1} aria-label="Намали">
        <Minus size={15} />
      </button>
      <span className="tabular">{value}</span>
      <button type="button" onClick={() => onChange(value + 1)} disabled={value >= 99} aria-label="Зголеми">
        <Plus size={15} />
      </button>
    </div>
  )
}

function MarketTotals({ comparison }) {
  const complete = comparison.markets.filter((m) => m.availableItems > 0)
  const max = Math.max(...complete.map((m) => Number(m.total)), 1)
  return (
    <ul className={styles.totals}>
      {comparison.markets.map((m) => {
        const best = m.market.id === comparison.cheapestCompleteMarketId
        return (
          <li key={m.market.id} className={best ? styles.bestMarket : undefined}>
            <div className={styles.totalHead}>
              <MarketBadge market={m.market} variant="mark" size={24} />
              {best && (
                <span className={styles.bestTag}>
                  <Crown size={12} /> Најевтино
                </span>
              )}
              <strong className="tabular">{m.availableItems > 0 ? formatPrice(m.total) : '-'}</strong>
            </div>
            <div className={styles.bar}>
              <span style={{ width: `${m.availableItems ? (Number(m.total) / max) * 100 : 0}%`, background: m.market.brandColor }} />
            </div>
            <span className={styles.availability}>
              {m.complete ? (
                'Ги има сите производи'
              ) : (
                <>
                  <TriangleAlert size={13} /> Недостасуваат {countLabel(m.missingItems, 'производ', 'производи')}
                </>
              )}
            </span>
          </li>
        )
      })}
    </ul>
  )
}

export default function ShoppingListPage() {
  const items = useShoppingList((s) => s.items)
  const setQuantity = useShoppingList((s) => s.setQuantity)
  const remove = useShoppingList((s) => s.remove)
  const clear = useShoppingList((s) => s.clear)

  const key = useMemo(() => items.map((i) => `${i.productId}x${i.quantity}`).join(','), [items])
  const { data: comparison, isLoading, isFetching, isError, refetch } = useQuery({
    queryKey: ['basket', key],
    queryFn: () => compareBasket(items),
    enabled: items.length > 0,
    placeholderData: (previous) => previous,
  })

  const splitByProduct = useMemo(
    () => Object.fromEntries((comparison?.splitLines ?? []).map((l) => [l.productId, l])),
    [comparison],
  )
  const bestMarket = comparison?.markets.find((m) => m.market.id === comparison.cheapestCompleteMarketId)
  const splitSavings = bestMarket ? Number(bestMarket.total) - Number(comparison.splitTotal) : 0

  if (items.length === 0) {
    return (
      <div className="container page">
        <PageHeader breadcrumbs={[{ label: 'Листа за пазарење' }]} title="Листа за пазарење" />
        <EmptyState
          icon={ShoppingBasket}
          title="Листата е празна"
          description="Додавајте производи со копчето „Додади“ и ние ќе пресметаме во кој маркет целата кошничка е најевтина."
          action={
            <Link to="/categories" className="btn btn-primary">
              Прелистај производи
            </Link>
          }
        />
      </div>
    )
  }

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Листа за пазарење' }]}
        title="Листа за пазарење"
        description="Листата се чува во вашиот прелистувач. Цените се пресметуваат според последното ажурирање."
        aside={
          <button type="button" className="btn btn-ghost btn-sm" onClick={clear}>
            <Trash size={15} /> Испразни ја листата
          </button>
        }
      />

      <div className={styles.layout}>
        <section className={styles.list} aria-label="Производи во листата">
          {items.map((item) => {
            const split = splitByProduct[item.productId]
            const unavailable = comparison?.unavailableProductIds.includes(item.productId)
            return (
              <article key={item.productId} className={styles.item}>
                <Link to={`/products/${item.productId}`} className={styles.itemImg}>
                  <ProductImage name={item.name} imageUrl={item.imageUrl} category={item.categorySlug} size="sm" />
                </Link>
                <div className={styles.itemBody}>
                  <Link to={`/products/${item.productId}`} className={styles.itemName}>
                    {item.name}
                  </Link>
                  {item.quantityLabel && <span className={styles.itemQty}>{item.quantityLabel}</span>}
                  {split && (
                    <span className={styles.itemBest}>
                      Најевтино во <MarketBadge market={split.market} /> по {formatPrice(split.unitPrice)}
                    </span>
                  )}
                  {unavailable && <span className="badge badge-danger">Моментално недостапно</span>}
                </div>
                <QuantityStepper value={item.quantity} onChange={(q) => setQuantity(item.productId, q)} />
                <strong className={`${styles.itemTotal} tabular`}>{split ? formatPrice(split.lineTotal) : '-'}</strong>
                <button type="button" className={`btn btn-ghost btn-icon ${styles.remove}`} onClick={() => remove(item.productId)} aria-label="Отстрани">
                  <Trash size={17} />
                </button>
              </article>
            )
          })}
        </section>

        <aside className={styles.summary}>
          {isError ? (
            <ErrorState onRetry={refetch} />
          ) : isLoading || !comparison ? (
            <Skeleton height={420} radius={24} />
          ) : (
            <>
              <div className={styles.split}>
                <span className={styles.splitLabel}>
                  <Sparkles size={15} /> Паметна комбинација
                </span>
                <strong className="tabular">{formatPrice(comparison.splitTotal)}</strong>
                <p>
                  Ако секој производ го купите таму каде што е најевтин
                  {splitSavings > 0 ? (
                    <>
                      , заштедувате <b className="tabular">{formatPrice(splitSavings)}</b> во однос на најевтиниот
                      поединечен маркет.
                    </>
                  ) : (
                    '.'
                  )}
                </p>
                {isFetching && (
                  <span className={styles.refreshing}>
                    <Spinner size={14} /> Се пресметува...
                  </span>
                )}
              </div>

              <div className={styles.card}>
                <h3>Цела листа во еден маркет</h3>
                <MarketTotals comparison={comparison} />
              </div>

              {bestMarket && (
                <div className={styles.recommend}>
                  <MarketMark market={bestMarket.market} size={40} />
                  <div>
                    <span>Препорака</span>
                    <strong>
                      Пазарете во {bestMarket.market.name} за {formatPrice(bestMarket.total)}
                    </strong>
                  </div>
                </div>
              )}
            </>
          )}
        </aside>
      </div>
    </div>
  )
}

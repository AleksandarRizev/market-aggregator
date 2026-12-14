import { useQuery } from '@tanstack/react-query'
import { ArrowDownRight, ArrowUpRight, CalendarClock, Crown } from 'lucide-react'
import { memo } from 'react'
import { fetchProductPrices } from '@/api/products'
import { ErrorState, Skeleton } from '@/components/common/Feedback'
import { MarketMark } from '@/components/common/MarketBadge'
import { formatPrice, formatRelative, formatShortDate } from '@/utils/format'
import styles from './PriceComparisonTable.module.css'

function PriceChange({ current, previous }) {
  if (previous === null || previous === undefined || Number(previous) === Number(current)) return <span className={styles.flat}>-</span>
  const diff = Number(current) - Number(previous)
  const up = diff > 0
  const Icon = up ? ArrowUpRight : ArrowDownRight
  return (
    <span className={`${styles.change} ${up ? styles.up : styles.down}`} title={`Претходно ${formatPrice(previous)}`}>
      <Icon size={15} />
      {up ? '+' : '-'}
      {formatPrice(Math.abs(diff))}
    </span>
  )
}

function PriceComparisonTable({ productId }) {
  const { data: offers, isLoading, isError, refetch, dataUpdatedAt } = useQuery({
    queryKey: ['product', productId, 'prices'],
    queryFn: () => fetchProductPrices(productId),
    refetchInterval: 5 * 60_000,
  })

  if (isError) return <ErrorState onRetry={refetch} />
  if (isLoading) {
    return (
      <div className={styles.wrap}>
        {[0, 1, 2].map((i) => (
          <Skeleton key={i} height={64} radius={14} style={{ marginBottom: 8 }} />
        ))}
      </div>
    )
  }

  const lastScraped = offers.map((o) => o.lastScrapedAt).filter(Boolean).sort().at(-1)

  return (
    <div className={styles.wrap}>
      <div className="scroll-x">
        <table className={styles.table}>
          <thead>
            <tr>
              <th>Маркет</th>
              <th className={styles.num}>Цена</th>
              <th className={styles.num}>Единечна цена</th>
              <th className={styles.num}>Промена</th>
              <th>Достапност</th>
            </tr>
          </thead>
          <tbody>
            {offers.map((offer) => (
              <tr key={offer.marketProductId} className={`${offer.cheapest ? styles.cheapest : ''} ${!offer.available ? styles.unavailable : ''}`}>
                <td>
                  <div className={styles.market}>
                    <MarketMark market={offer.market} size={36} />
                    <div className={styles.marketText}>
                      <strong>
                        {offer.market.name}
                        {offer.cheapest && (
                          <span className={styles.best}>
                            <Crown size={12} /> Најевтино
                          </span>
                        )}
                      </strong>
                      <span title="Назив во маркетот">{offer.marketProductName}</span>
                    </div>
                  </div>
                </td>
                <td className={styles.num}>
                  <div className={styles.priceCell}>
                    <strong className={`${styles.price} tabular`}>{formatPrice(offer.currentPrice)}</strong>
                    {offer.regularPrice && (
                      <span className={styles.promo}>
                        <s className="tabular">{formatPrice(offer.regularPrice)}</s>
                        {offer.discountPercent && <span className="badge badge-discount">-{offer.discountPercent}%</span>}
                      </span>
                    )}
                    {offer.promoEndsOn && (
                      <span className={styles.until}>
                        <CalendarClock size={12} /> до {formatShortDate(offer.promoEndsOn)}
                      </span>
                    )}
                  </div>
                </td>
                <td className={`${styles.num} ${styles.unitCell}`} data-label="Ед. цена">
                  {offer.unitPrice ? (
                    <span className="tabular">
                      {formatPrice(offer.unitPrice)}
                      <small>/{offer.unitPriceLabel}</small>
                    </span>
                  ) : (
                    <span className={styles.muted}>{offer.unitPriceText ?? '-'}</span>
                  )}
                </td>
                <td className={`${styles.num} ${styles.changeCell}`}>
                  <PriceChange current={offer.currentPrice} previous={offer.previousPrice} />
                </td>
                <td className={styles.availabilityCell}>
                  {offer.available ? (
                    <span className="badge badge-green">Достапно</span>
                  ) : (
                    <span className="badge badge-muted">Недостапно</span>
                  )}
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      <p className={styles.footnote}>
        Цените се преземени {lastScraped ? formatRelative(lastScraped) : ''} од официјалните ценовници на маркетите.
        {dataUpdatedAt ? ' Табелата автоматски се освежува.' : ''}
      </p>
    </div>
  )
}

export default memo(PriceComparisonTable)

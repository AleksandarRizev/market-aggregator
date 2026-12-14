import { BadgePercent, Scale, X } from 'lucide-react'
import { MarketMark } from '@/components/common/MarketBadge'
import { useCategories, useMarkets } from '@/hooks/useCatalog'
import { formatNumber } from '@/utils/format'
import PriceRangeSlider from './PriceRangeSlider'
import styles from './FilterSidebar.module.css'

const PRICE_MAX = 3000

export default function FilterSidebar({
  listing,
  marketCounts,
  showCategory = false,
  lockedMarket = null,
  hidePromo = false,
  onClose,
}) {
  const { params, markets, setParam, setParams, toggleMarket, reset, activeCount } = listing
  const { data: allMarkets = [] } = useMarkets()
  const { data: categories = [] } = useCategories()

  return (
    <div className={styles.sidebar}>
      <div className={styles.head}>
        <h3>Филтри</h3>
        {activeCount > 0 && (
          <button type="button" className={styles.clear} onClick={() => reset(['q', 'sort'])}>
            Исчисти ({activeCount})
          </button>
        )}
        {onClose && (
          <button type="button" className="btn btn-ghost btn-icon" onClick={onClose} aria-label="Затвори филтри">
            <X size={20} />
          </button>
        )}
      </div>

      {showCategory && (
        <section className={styles.group}>
          <h4>Категорија</h4>
          <select className="select" value={params.category} onChange={(e) => setParam('category', e.target.value)}>
            <option value="">Сите категории</option>
            {categories.map((c) => (
              <optgroup key={c.id} label={c.name}>
                <option value={c.slug}>Сè од {c.name}</option>
                {c.children.map((sub) => (
                  <option key={sub.id} value={sub.slug}>
                    {sub.name}
                  </option>
                ))}
              </optgroup>
            ))}
          </select>
        </section>
      )}

      {!lockedMarket && (
        <section className={styles.group}>
          <h4>Маркети</h4>
          <div className={styles.markets}>
            {allMarkets.map((m) => {
              const count = marketCounts ? (marketCounts[m.slug] ?? 0) : null
              return (
                <label key={m.id} className={`checkbox ${styles.marketRow} ${count === 0 ? styles.marketEmpty : ''}`}>
                  <input type="checkbox" checked={markets.includes(m.slug)} onChange={() => toggleMarket(m.slug)} />
                  <MarketMark market={m} size={22} />
                  <span className={styles.marketName}>{m.name}</span>
                  {count !== null && <span className={styles.marketCount}>{formatNumber(count)}</span>}
                </label>
              )
            })}
          </div>
        </section>
      )}

      <section className={styles.group}>
        <h4>Цена (најниска понуда)</h4>
        <PriceRangeSlider
          key={`${params.minPrice}-${params.maxPrice}`}
          min={0}
          max={PRICE_MAX}
          value={[params.minPrice ? Number(params.minPrice) : 0, params.maxPrice ? Number(params.maxPrice) : PRICE_MAX]}
          onChange={([lo, hi]) => setParams({ minPrice: lo, maxPrice: hi })}
        />
      </section>

      <section className={styles.group}>
        <h4>Прикажи</h4>
        {!hidePromo && (
          <label className={styles.toggle}>
            <span className={styles.toggleIcon}>
              <BadgePercent size={17} />
            </span>
            <span className={styles.toggleText}>
              Само на акција
              <small>Производи со попуст</small>
            </span>
            <input type="checkbox" checked={params.promo} onChange={(e) => setParam('promo', e.target.checked)} />
            <span className={styles.switch} />
          </label>
        )}
        <label className={styles.toggle}>
          <span className={styles.toggleIcon}>
            <Scale size={17} />
          </span>
          <span className={styles.toggleText}>
            Во сите маркети
            <small>Се продаваат во сите {allMarkets.length || ''} маркети</small>
          </span>
          <input type="checkbox" checked={params.allMarkets} onChange={(e) => setParam('allMarkets', e.target.checked)} />
          <span className={styles.switch} />
        </label>
      </section>
    </div>
  )
}

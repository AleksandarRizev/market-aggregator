import { Check, Heart, PiggyBank, Plus } from 'lucide-react'
import { memo } from 'react'
import { Link } from 'react-router-dom'
import MarketBadge from '@/components/common/MarketBadge'
import ProductImage from '@/components/common/ProductImage'
import { useShoppingList } from '@/store/shoppingListStore'
import { toast } from '@/store/toastStore'
import { countLabel, formatPrice } from '@/utils/format'
import styles from './ProductCard.module.css'

const MAX_OFFERS = 4

function ProductCard({ product, isFavourite, onToggleFavourite }) {
  const inList = useShoppingList((s) => s.items.some((i) => i.productId === product.id))
  const addToList = useShoppingList((s) => s.add)

  const offers = product.offers ?? []
  const comparable = product.offerCount > 1
  const savings = Number(product.savings ?? 0)

  const handleFavourite = (e) => {
    e.preventDefault()
    e.stopPropagation()
    onToggleFavourite?.(product)
  }

  const handleAdd = (e) => {
    e.preventDefault()
    e.stopPropagation()
    addToList(product)
    toast.success('Додадено во листата', product.name)
  }

  return (
    <Link to={`/products/${product.id}`} className={styles.card}>
      <div className={styles.media}>
        <ProductImage name={product.name} imageUrl={product.imageUrl} category={product.category} />
        {product.maxDiscount ? <span className={`badge badge-discount ${styles.discount}`}>-{product.maxDiscount}%</span> : null}
        {onToggleFavourite && (
          <button
            type="button"
            className={`${styles.heart} ${isFavourite ? styles.hearted : ''}`}
            onClick={handleFavourite}
            aria-label={isFavourite ? 'Отстрани од омилени' : 'Додади во омилени'}
            aria-pressed={isFavourite}
          >
            <Heart size={18} strokeWidth={2.2} />
          </button>
        )}
      </div>

      <div className={styles.body}>
        {product.category && <span className={styles.category}>{product.category.name}</span>}
        <h3 className={styles.name} title={product.name}>
          {product.name}
        </h3>
        <span className={styles.quantity}>{product.quantity || ' '}</span>

        <div className={styles.priceRow}>
          <div className={styles.price}>
            {comparable && <span className={styles.from}>од</span>}
            <span className={`${styles.amount} tabular`}>{formatPrice(product.minPrice, { suffix: false })}</span>
            <span className={styles.currency}>ден.</span>
          </div>
        </div>

        <ul className={styles.offers}>
          {offers.slice(0, MAX_OFFERS).map((offer) => (
            <li key={offer.market.id} className={offer.cheapest ? styles.cheapest : undefined}>
              <MarketBadge market={offer.market} />
              <span className={`${styles.offerPrice} tabular`}>
                {offer.discountPercent ? <span className={styles.offerPromo}>-{offer.discountPercent}%</span> : null}
                {formatPrice(offer.price)}
              </span>
            </li>
          ))}
        </ul>
      </div>

      <div className={styles.footer}>
        {comparable && savings > 0 ? (
          <span className={styles.savings} title={`Разлика меѓу најскапиот и најевтиниот маркет: ${formatPrice(savings)}`}>
            <PiggyBank size={14} strokeWidth={2} aria-hidden="true" />
            <span className={styles.savingsLabel}>
              заштеда<span className={styles.savingsUpTo}> до</span>
            </span>
            <strong className="tabular">{formatPrice(savings)}</strong>
          </span>
        ) : (
          <span className={styles.offerCount}>{countLabel(product.offerCount, 'маркет', 'маркети')}</span>
        )}
        <button
          type="button"
          className={`${styles.add} ${inList ? styles.added : ''}`}
          onClick={handleAdd}
          aria-label="Додади во листата за пазарење"
          aria-pressed={inList}
          title={inList ? 'Во листата за пазарење' : 'Додади во листата за пазарење'}
        >
          {inList ? <Check size={18} strokeWidth={2.5} /> : <Plus size={18} strokeWidth={2.5} />}
        </button>
      </div>
    </Link>
  )
}

export default memo(ProductCard)

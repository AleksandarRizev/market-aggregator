import { useQuery } from '@tanstack/react-query'
import {
  ArrowRight,
  BadgePercent,
  Bell,
  ChartLine,
  LayoutGrid,
  Scale,
  ShoppingBasket,
  Sparkles,
  TrendingDown,
} from 'lucide-react'
import { Link } from 'react-router-dom'
import { fetchPriceDrops, fetchProducts, fetchPromotions, fetchRecent, fetchStats } from '@/api/products'
import EmbroideryPattern from '@/components/common/EmbroideryPattern'
import { EmptyState, ErrorState, Skeleton } from '@/components/common/Feedback'
import MarketBadge, { MarketMark } from '@/components/common/MarketBadge'
import ProductImage from '@/components/common/ProductImage'
import SectionHeader from '@/components/common/SectionHeader'
import SearchBar from '@/components/layout/SearchBar'
import ProductGrid from '@/components/product/ProductGrid'
import { useCategories, useMarkets } from '@/hooks/useCatalog'
import { categoryMeta } from '@/utils/categoryMeta'
import { countLabel, formatNumber, formatPrice, formatRelative } from '@/utils/format'
import styles from './HomePage.module.css'

const POPULAR_SEARCHES = ['млеко', 'кафе', 'јајца', 'масло', 'сирење', 'пиво', 'детергент', 'чоколадо']

const SECTION_SIZE = 10

function diversify(products = [], limit = SECTION_SIZE) {
  const picked = []
  const seen = new Set()
  for (const p of products) {
    const key = p.category?.id ?? `product-${p.id}`
    if (!seen.has(key)) {
      seen.add(key)
      picked.push(p)
    }
  }
  for (const p of products) {
    if (picked.length >= limit) break
    if (!picked.includes(p)) picked.push(p)
  }
  return picked.slice(0, limit)
}

function HeroShowcase({ product, loading }) {
  if (loading || !product) {
    return (
      <div className={styles.showcase}>
        <Skeleton height={20} width="60%" />
        <Skeleton height={14} width="40%" style={{ marginTop: 10 }} />
        {[0, 1, 2].map((i) => (
          <Skeleton key={i} height={46} radius={12} style={{ marginTop: 14 }} />
        ))}
      </div>
    )
  }
  const offers = [...product.offers].sort((a, b) => a.price - b.price)
  const max = Math.max(...offers.map((o) => Number(o.price)))
  return (
    <Link to={`/products/${product.id}`} className={`${styles.showcase} fade-up`}>
      <div className={styles.showcaseHead}>
        <ProductImage name={product.name} imageUrl={product.imageUrl} category={product.category} size="sm" className={styles.showcaseImg} />
        <div>
          <span className={styles.showcaseLabel}>Споредба во живо</span>
          <h3 className={styles.showcaseName}>{product.name}</h3>
        </div>
      </div>
      <ul className={styles.showcaseList}>
        {offers.map((o, i) => (
          <li key={o.market.id} className={i === 0 ? styles.showcaseBest : undefined}>
            <MarketBadge market={o.market} variant="mark" size={26} />
            <span className={styles.showcaseBar}>
              <span style={{ width: `${Math.max(12, (Number(o.price) / max) * 100)}%` }} />
            </span>
            <strong className="tabular">{formatPrice(o.price)}</strong>
          </li>
        ))}
      </ul>
      <div className={styles.showcaseFoot}>
        <span>Заштедувате</span>
        <strong className="tabular">{formatPrice(product.savings)}</strong>
      </div>
    </Link>
  )
}

function StatsRow({ stats }) {
  const items = [
    { value: stats?.productCount, label: 'производи во 2+ маркети' },
    { value: stats?.allMarketsProducts, label: `во сите ${stats?.marketCount ?? ''} маркети` },
    { value: stats?.promotionCount, label: 'активни акции' },
  ]
  return (
    <dl className={styles.stats}>
      {items.map((item) => (
        <div key={item.label}>
          <dt className="tabular">{item.value === undefined ? '-' : formatNumber(item.value)}</dt>
          <dd>{item.label}</dd>
        </div>
      ))}
      {stats?.lastUpdated && (
        <div className={styles.updated}>
          <dt>
            <span className={styles.liveDot} /> Ажурирано
          </dt>
          <dd>{formatRelative(stats.lastUpdated)}</dd>
        </div>
      )}
    </dl>
  )
}

function CategoryTiles() {
  const { data: categories, isLoading } = useCategories()
  if (isLoading) {
    return (
      <div className={styles.categories}>
        {Array.from({ length: 18 }, (_, i) => (
          <Skeleton key={i} height={74} radius={16} />
        ))}
      </div>
    )
  }
  return (
    <div className={styles.categories}>
      {categories?.map((c) => {
        const meta = categoryMeta(c.slug)
        const Icon = meta.icon
        return (
          <Link key={c.id} to={`/categories/${c.slug}`} className={styles.categoryTile} style={{ '--tile-bg': meta.bg, '--tile-fg': meta.fg }}>
            <span className={styles.categoryIcon}>
              <Icon size={22} strokeWidth={1.8} />
            </span>
            <span className={styles.categoryText}>
              <span className={styles.categoryName}>{c.name}</span>
              <span className={styles.categoryCount}>{countLabel(c.productCount, 'производ', 'производи')}</span>
            </span>
          </Link>
        )
      })}
      <Link to="/categories" className={`${styles.categoryTile} ${styles.categoryAll}`}>
        <span className={styles.categoryIcon}>
          <LayoutGrid size={22} strokeWidth={1.8} />
        </span>
        <span className={styles.categoryText}>
          <span className={styles.categoryName}>Сите категории</span>
          <span className={styles.categoryCount}>
            Со подкатегории <ArrowRight size={13} />
          </span>
        </span>
      </Link>
    </div>
  )
}

function PriceDropList() {
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ['price-drops', 6],
    queryFn: () => fetchPriceDrops(6, 7),
    refetchInterval: 5 * 60_000,
  })
  if (isError) return <ErrorState onRetry={refetch} />
  if (!isLoading && data?.length === 0) {
    return (
      <EmptyState
        icon={ChartLine}
        compact
        title="Сè уште нема намалувања"
        description="Историјата на цени се гради со секое ноќно ажурирање. Наскоро тука ќе ги видите производите чија цена паднала."
      />
    )
  }
  return (
    <div className={styles.drops}>
      {isLoading
        ? Array.from({ length: 6 }, (_, i) => <Skeleton key={i} height={96} radius={18} />)
        : data.map((drop) => (
            <Link key={`${drop.product.id}-${drop.market.id}`} to={`/products/${drop.product.id}`} className={styles.drop}>
              <ProductImage name={drop.product.name} imageUrl={drop.product.imageUrl} category={drop.product.category} size="sm" className={styles.dropImg} />
              <div className={styles.dropBody}>
                <span className={styles.dropName}>{drop.product.name}</span>
                <MarketBadge market={drop.market} />
              </div>
              <div className={styles.dropPrices}>
                <span className={`${styles.dropPercent} tabular`}>
                  <TrendingDown size={14} /> {drop.dropPercent}%
                </span>
                <strong className="tabular">{formatPrice(drop.newPrice)}</strong>
                <s className="tabular">{formatPrice(drop.oldPrice)}</s>
              </div>
            </Link>
          ))}
    </div>
  )
}

function MarketStrip() {
  const { data: markets = [] } = useMarkets()
  return (
    <div className={styles.markets}>
      {markets.map((m) => (
        <Link key={m.id} to={`/markets/${m.slug}`} className={styles.marketCard}>
          <MarketMark market={m} size={48} />
          <div>
            <strong>{m.name}</strong>
            <span>{countLabel(m.productCount, 'производ', 'производи')}</span>
          </div>
          <ArrowRight size={18} className={styles.marketArrow} />
        </Link>
      ))}
    </div>
  )
}

const STEPS = [
  { icon: Scale, title: 'Споредете', text: 'Секој производ со цените од сите маркети на едно место, со најевтината понуда веднаш видлива.' },
  { icon: Bell, title: 'Поставете известување', text: 'Изберете целна цена и ќе ве известиме кога производот ќе стане поевтин.' },
  { icon: ShoppingBasket, title: 'Пазарете паметно', text: 'Направете листа и дознајте во кој маркет целата кошничка е најевтина.' },
]

export default function HomePage() {
  const statsQuery = useQuery({ queryKey: ['stats'], queryFn: fetchStats })
  const savingsQuery = useQuery({
    queryKey: ['products', 'home-savings', 60],
    queryFn: () => fetchProducts({ sort: 'savings_desc', size: 60 }),
    select: (page) => diversify(page.content),
  })
  const promoQuery = useQuery({
    queryKey: ['products', 'home-promotions', 60],
    queryFn: () => fetchPromotions({ size: 60 }),
    select: (page) => diversify(page.content),
  })
  const recentQuery = useQuery({ queryKey: ['products', 'recent', SECTION_SIZE], queryFn: () => fetchRecent(SECTION_SIZE) })

  const showcase = savingsQuery.data?.find((p) => p.offerCount >= 2)
  const { data: markets = [] } = useMarkets()
  const marketNames = markets.map((m) => m.name).join(' · ')

  return (
    <>
      <section className={styles.hero}>
        <EmbroideryPattern className={styles.pattern} />
        <div className={`container ${styles.heroInner}`}>
          <div className={styles.heroText}>
            <span className={styles.heroBadge}>
              <Sparkles size={15} /> {marketNames || 'Споредба на цени во маркетите'}
            </span>
            <h1 className={styles.heroTitle}>
              Истата кошничка,
              <br />
              <span>пониска сметка.</span>
            </h1>
            <p className={styles.heroLead}>
              Споредете ги цените на илјадници производи во македонските маркети, следете ја историјата на цените
              и дознајте каде да пазарите најевтино.
            </p>
            <div className={styles.heroSearch}>
              <SearchBar size="lg" />
            </div>
            <div className={styles.chips}>
              <span>Често барано:</span>
              {POPULAR_SEARCHES.map((q) => (
                <Link key={q} to={`/search?q=${encodeURIComponent(q)}`} className={styles.chip}>
                  {q}
                </Link>
              ))}
            </div>
            <StatsRow stats={statsQuery.data} />
          </div>
          <div className={styles.heroVisual}>
            <HeroShowcase product={showcase} loading={savingsQuery.isLoading} />
          </div>
        </div>
      </section>

      <div className="container">
        <section className={styles.sectionFirst}>
          <SectionHeader eyebrow="Прелистајте" title="Категории" to="/categories" linkLabel="Сите категории" />
          <CategoryTiles />
        </section>

        <section className="section">
          <SectionHeader
            icon={TrendingDown}
            title="Најголеми падови на цени"
            description="Производи чија цена е намалена во последните 7 дена."
          />
          <PriceDropList />
        </section>

        <section className="section">
          <SectionHeader
            icon={Scale}
            title="Најголеми разлики меѓу маркетите"
            description="Истиот производ, различна цена. Овде разликата е најголема."
            to="/search?sort=savings_desc"
          />
          {savingsQuery.isError ? (
            <ErrorState onRetry={savingsQuery.refetch} />
          ) : (
            <ProductGrid products={savingsQuery.data} loading={savingsQuery.isLoading} skeletonCount={SECTION_SIZE} fullRows />
          )}
        </section>

        <section className="section">
          <SectionHeader
            icon={BadgePercent}
            title="Актуелни акции"
            description="Најголемите попусти што маркетите ги објавиле денес."
            to="/akcii"
          />
          {promoQuery.isError ? (
            <ErrorState onRetry={promoQuery.refetch} />
          ) : (
            <ProductGrid products={promoQuery.data} loading={promoQuery.isLoading} skeletonCount={SECTION_SIZE} fullRows />
          )}
        </section>

        <section className={`section ${styles.how}`}>
          {STEPS.map((step, i) => (
            <div key={step.title} className={styles.step}>
              <span className={styles.stepIcon}>
                <step.icon size={22} />
              </span>
              <span className={styles.stepNo}>0{i + 1}</span>
              <h3>{step.title}</h3>
              <p>{step.text}</p>
            </div>
          ))}
        </section>

        <section className="section">
          <SectionHeader eyebrow="Ново" title="Неодамна додадени производи" to="/search?sort=newest" />
          <ProductGrid products={recentQuery.data} loading={recentQuery.isLoading} skeletonCount={SECTION_SIZE} fullRows />
        </section>

        <section className="section">
          <SectionHeader eyebrow="Маркети" title="Каде ги следиме цените" to="/markets" linkLabel="За маркетите" />
          <MarketStrip />
        </section>
      </div>
    </>
  )
}

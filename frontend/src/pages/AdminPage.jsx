import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import {
  Activity,
  BadgePercent,
  Bell,
  Database,
  Layers,
  Pencil,
  RefreshCw,
  Scale,
  Search,
  Tags,
  Users,
} from 'lucide-react'
import { useState } from 'react'
import { Link } from 'react-router-dom'
import { fetchAdminProducts, fetchAdminStats, reclassifyProducts, triggerScrape } from '@/api/admin'
import { errorMessage } from '@/api/client'
import { MarketScrapeCards, ScrapeLogTable } from '@/components/admin/ScrapePanel'
import MaintenancePanel from '@/components/admin/MaintenancePanel'
import ProductEditModal from '@/components/admin/ProductEditModal'
import { ErrorState, Skeleton } from '@/components/common/Feedback'
import MarketBadge from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import ProductImage from '@/components/common/ProductImage'
import SectionHeader from '@/components/common/SectionHeader'
import { useCategories } from '@/hooks/useCatalog'
import { useDebounce } from '@/hooks/useDebounce'
import { toast } from '@/store/toastStore'
import { formatNumber, formatPrice } from '@/utils/format'
import styles from '@/components/admin/Admin.module.css'

function StatCards({ stats }) {
  const cards = [
    { icon: Database, label: 'Производи', value: stats.totalProducts },
    { icon: Scale, label: 'Прикажани (2+ маркети)', value: stats.comparableProducts },
    { icon: Layers, label: 'Понуди', value: stats.totalOffers },
    { icon: BadgePercent, label: 'Акции', value: stats.promotions },
    { icon: Activity, label: 'Промени на цени (24ч)', value: stats.priceChangesLast24h },
    { icon: Users, label: 'Корисници', value: stats.totalUsers },
    { icon: Bell, label: 'Активни известувања', value: stats.activeAlerts },
    { icon: Tags, label: 'Некатегоризирани', value: stats.uncategorizedProducts },
  ]
  return (
    <div className={styles.stats}>
      {cards.map((c) => (
        <div key={c.label} className={styles.stat}>
          <span className={styles.statIcon}>
            <c.icon size={18} />
          </span>
          <span className={styles.statLabel}>{c.label}</span>
          <strong className="tabular">{formatNumber(c.value)}</strong>
        </div>
      ))}
    </div>
  )
}

function ProductManager() {
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState('')
  const [page, setPage] = useState(0)
  const [editing, setEditing] = useState(null)
  const debounced = useDebounce(search.trim(), 300)
  const { data: categories = [] } = useCategories()

  const { data, isLoading, isError, refetch, isFetching } = useQuery({
    queryKey: ['admin', 'products', debounced, category, page],
    queryFn: () => fetchAdminProducts({ search: debounced, category, page, size: 15 }),
    placeholderData: (previous) => previous,
  })

  return (
    <div className={styles.tableCard}>
      <div className={styles.toolbar}>
        <div className={styles.searchInput}>
          <Search size={16} />
          <input
            className="input"
            placeholder="Пребарај по име..."
            value={search}
            onChange={(e) => {
              setSearch(e.target.value)
              setPage(0)
            }}
          />
        </div>
        <select
          className="select"
          value={category}
          onChange={(e) => {
            setCategory(e.target.value)
            setPage(0)
          }}
        >
          <option value="">Сите категории</option>
          {categories.map((c) => (
            <optgroup key={c.id} label={c.name}>
              <option value={c.slug}>Сè од {c.name}</option>
              {c.children.map((s) => (
                <option key={s.id} value={s.slug}>
                  {s.name}
                </option>
              ))}
            </optgroup>
          ))}
        </select>
      </div>
      {isError ? (
        <ErrorState onRetry={refetch} />
      ) : isLoading ? (
        <Skeleton height={400} radius={12} />
      ) : (
        <div className={`scroll-x ${isFetching ? styles.dim : ''}`}>
          <table className={styles.table}>
            <thead>
              <tr>
                <th>Производ</th>
                <th>Категорија</th>
                <th>Маркети</th>
                <th className={styles.num}>Најниска</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {data.content.map((p) => (
                <tr key={p.id}>
                  <td>
                    <div className={styles.productCell}>
                      <ProductImage name={p.name} imageUrl={p.imageUrl} category={p.category} size="sm" className={styles.thumb} />
                      <div>
                        <Link to={`/products/${p.id}`} className={styles.productName}>
                          {p.name}
                        </Link>
                        <span className={styles.productMeta}>
                          #{p.id} {p.brand && `· ${p.brand}`} {p.quantity && `· ${p.quantity}`}
                        </span>
                      </div>
                    </div>
                  </td>
                  <td className={styles.categoryCell}>{p.category?.name}</td>
                  <td>
                    <div className={styles.marketList}>
                      {p.offers.map((o) => (
                        <MarketBadge key={o.market.id} market={o.market} />
                      ))}
                    </div>
                  </td>
                  <td className={`${styles.num} tabular`}>{formatPrice(p.minPrice)}</td>
                  <td className={styles.num}>
                    <button type="button" className="btn btn-outline btn-sm" onClick={() => setEditing(p.id)}>
                      <Pencil size={14} /> Уреди
                    </button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
      {data && data.totalPages > 1 && (
        <div className={styles.pager}>
          <button type="button" className="btn btn-ghost btn-sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
            Претходна
          </button>
          <span>
            {page + 1} / {formatNumber(data.totalPages)} ({formatNumber(data.totalElements)} производи)
          </span>
          <button type="button" className="btn btn-ghost btn-sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>
            Следна
          </button>
        </div>
      )}
      {editing && <ProductEditModal productId={editing} onClose={() => setEditing(null)} />}
    </div>
  )
}

export default function AdminPage() {
  const queryClient = useQueryClient()
  const statsQuery = useQuery({
    queryKey: ['admin', 'stats'],
    queryFn: fetchAdminStats,
    refetchInterval: (query) => (query.state.data?.scrapeRunning ? 3000 : 30_000),
  })
  const stats = statsQuery.data

  const scrapeAll = useMutation({
    mutationFn: () => triggerScrape('all'),
    onSuccess: () => {
      toast.success('Ажурирањето на сите маркети започна')
      queryClient.invalidateQueries({ queryKey: ['admin'] })
    },
    onError: (e) => toast.error('Не може да се започне', errorMessage(e)),
  })
  const reclassify = useMutation({
    mutationFn: reclassifyProducts,
    onSuccess: (r) => {
      toast.success('Категоризацијата е завршена', `Променети ${formatNumber(r.updatedProducts)} производи`)
      queryClient.invalidateQueries()
    },
    onError: (e) => toast.error('Грешка', errorMessage(e)),
  })

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Администрација' }]}
        title="Администрација"
        description="Статистики, ажурирање на цените и управување со производите."
        aside={
          <div className={styles.headerActions}>
            <button type="button" className="btn btn-outline" onClick={() => reclassify.mutate()} disabled={reclassify.isPending}>
              <Tags size={16} /> {reclassify.isPending ? 'Се категоризира...' : 'Повторна категоризација'}
            </button>
            <button
              type="button"
              className="btn btn-accent"
              onClick={() => scrapeAll.mutate()}
              disabled={scrapeAll.isPending || stats?.scrapeRunning}
            >
              <RefreshCw size={16} className={stats?.scrapeRunning ? styles.spin : undefined} />
              {stats?.scrapeRunning ? 'Ажурирањето е во тек' : 'Ажурирај ги сите'}
            </button>
          </div>
        }
      />

      {statsQuery.isError ? (
        <ErrorState onRetry={statsQuery.refetch} />
      ) : !stats ? (
        <Skeleton height={220} radius={20} />
      ) : (
        <>
          <StatCards stats={stats} />
          <section className="section">
            <SectionHeader title="Маркети и ажурирање" description="Автоматското ажурирање е секоја ноќ во 02:00 часот." />
            <MarketScrapeCards stats={stats} />
          </section>
          <section className="section">
            <SectionHeader title="Поврзување и слики" description="Алатки што го одржуваат каталогот уреден." />
            <MaintenancePanel />
          </section>
          <section className="section">
            <SectionHeader title="Дневник на ажурирања" />
            <ScrapeLogTable running={stats.scrapeRunning} />
          </section>
        </>
      )}

      <section className="section">
        <SectionHeader title="Производи" description="Уредете име, слика или категорија, или поврзете ист производ од различни маркети." />
        <ProductManager />
      </section>
    </div>
  )
}

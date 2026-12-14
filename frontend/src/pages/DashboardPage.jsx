import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Bell, BellOff, BellRing, Check, Heart, Pencil, Trash, X } from 'lucide-react'
import { useEffect, useState } from 'react'
import { Link, useSearchParams } from 'react-router-dom'
import { deleteAlert, fetchAlerts, markAlertsSeen, updateAlert } from '@/api/alerts'
import { errorMessage } from '@/api/client'
import { fetchFavourites } from '@/api/favourites'
import { EmptyState, ErrorState, Skeleton } from '@/components/common/Feedback'
import MarketBadge from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import ProductImage from '@/components/common/ProductImage'
import ProductGrid from '@/components/product/ProductGrid'
import { useAuth } from '@/hooks/useAuth'
import { toast } from '@/store/toastStore'
import { countLabel, formatDate, formatPrice } from '@/utils/format'
import styles from './DashboardPage.module.css'

function FavouritesTab() {
  const { data, isLoading, isError, refetch } = useQuery({ queryKey: ['me', 'favourites', 'list'], queryFn: fetchFavourites })
  if (isError) return <ErrorState onRetry={refetch} />
  if (!isLoading && data.length === 0) {
    return (
      <EmptyState
        icon={Heart}
        title="Немате омилени производи"
        description="Кликнете на срцето кај кој било производ за да го зачувате овде."
        action={
          <Link to="/categories" className="btn btn-primary">
            Прелистај производи
          </Link>
        }
      />
    )
  }
  return <ProductGrid products={data?.map((f) => f.product).filter(Boolean)} loading={isLoading} skeletonCount={4} />
}

function AlertStatus({ alert }) {
  if (alert.triggeredAt) {
    return (
      <span className={`${styles.status} ${styles.triggered}`}>
        <BellRing size={14} /> Цената падна на {formatPrice(alert.triggeredPrice)}
        {alert.triggeredMarket && ` во ${alert.triggeredMarket.name}`} · {formatDate(alert.triggeredAt)}
      </span>
    )
  }
  if (!alert.active) {
    return (
      <span className={`${styles.status} ${styles.paused}`}>
        <BellOff size={14} /> Паузирано
      </span>
    )
  }
  return (
    <span className={`${styles.status} ${styles.active}`}>
      <Bell size={14} /> Активно
    </span>
  )
}

function AlertRow({ alert }) {
  const queryClient = useQueryClient()
  const [editing, setEditing] = useState(false)
  const [target, setTarget] = useState(String(alert.targetPrice))

  const invalidate = () => {
    queryClient.invalidateQueries({ queryKey: ['me', 'alerts'] })
    queryClient.invalidateQueries({ queryKey: ['me', 'notifications'] })
  }

  const update = useMutation({
    mutationFn: (payload) => updateAlert(alert.id, payload),
    onSuccess: (updated) => {
      invalidate()
      setEditing(false)
      if (updated.triggeredAt && !alert.triggeredAt) toast.success('Целната цена е веќе постигната')
    },
    onError: (e) => toast.error('Промената не е зачувана', errorMessage(e)),
  })
  const remove = useMutation({
    mutationFn: () => deleteAlert(alert.id),
    onSuccess: () => {
      invalidate()
      toast.success('Известувањето е избришано')
    },
  })

  const product = alert.product
  const distance =
    alert.currentPrice && !alert.triggeredAt
      ? Math.round(((Number(alert.currentPrice) - Number(alert.targetPrice)) / Number(alert.currentPrice)) * 100)
      : null

  return (
    <article className={`${styles.alert} ${alert.triggeredAt && !alert.seen ? styles.alertNew : ''}`}>
      <Link to={`/products/${product.id}`} className={styles.alertImg}>
        <ProductImage name={product.name} imageUrl={product.imageUrl} category={product.category} size="sm" />
      </Link>
      <div className={styles.alertBody}>
        <Link to={`/products/${product.id}`} className={styles.alertName}>
          {product.name}
        </Link>
        <div className={styles.alertMeta}>
          {alert.market ? <MarketBadge market={alert.market} /> : <span>Било кој маркет</span>}
          <span>·</span>
          <span>Сега: {alert.currentPrice ? formatPrice(alert.currentPrice) : 'недостапно'}</span>
          {distance !== null && distance > 0 && <span className={styles.distance}>уште {distance}%</span>}
        </div>
        <AlertStatus alert={alert} />
      </div>

      <div className={styles.target}>
        <span>Целна цена</span>
        {editing ? (
          <form
            className={styles.editForm}
            onSubmit={(e) => {
              e.preventDefault()
              update.mutate({ targetPrice: Number(target) })
            }}
          >
            <input className="input" type="number" min="1" value={target} onChange={(e) => setTarget(e.target.value)} autoFocus />
            <button type="submit" className="btn btn-primary btn-icon btn-sm" aria-label="Зачувај" disabled={update.isPending}>
              <Check size={16} />
            </button>
            <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => setEditing(false)} aria-label="Откажи">
              <X size={16} />
            </button>
          </form>
        ) : (
          <strong className="tabular">{formatPrice(alert.targetPrice)}</strong>
        )}
      </div>

      <div className={styles.alertActions}>
        {!editing && (
          <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => setEditing(true)} aria-label="Измени">
            <Pencil size={16} />
          </button>
        )}
        {alert.triggeredAt || !alert.active ? (
          <button type="button" className="btn btn-outline btn-sm" onClick={() => update.mutate({ active: true })}>
            Активирај
          </button>
        ) : (
          <button type="button" className="btn btn-ghost btn-sm" onClick={() => update.mutate({ active: false })}>
            Паузирај
          </button>
        )}
        <button type="button" className="btn btn-ghost btn-icon btn-sm" onClick={() => remove.mutate()} aria-label="Избриши">
          <Trash size={16} />
        </button>
      </div>
    </article>
  )
}

function AlertsTab() {
  const queryClient = useQueryClient()
  const { data, isLoading, isError, refetch } = useQuery({ queryKey: ['me', 'alerts'], queryFn: fetchAlerts })
  const hasUnseen = data?.some((a) => a.triggeredAt && !a.seen)

  useEffect(() => {
    if (!hasUnseen) return undefined
    const timer = setTimeout(() => {
      markAlertsSeen().then(() => queryClient.invalidateQueries({ queryKey: ['me', 'notifications'] }))
    }, 1500)
    return () => clearTimeout(timer)
  }, [hasUnseen, queryClient])

  if (isError) return <ErrorState onRetry={refetch} />
  if (isLoading) return <Skeleton height={300} radius={20} />
  if (data.length === 0) {
    return (
      <EmptyState
        icon={Bell}
        title="Немате известувања за цени"
        description="Отворете производ и кликнете на „Известување“ за да ве известиме кога цената ќе падне."
      />
    )
  }
  const triggered = data.filter((a) => a.triggeredAt)
  const others = data.filter((a) => !a.triggeredAt)
  return (
    <div className={styles.alerts}>
      {triggered.length > 0 && (
        <>
          <h3 className={styles.groupTitle}>Активирани</h3>
          {triggered.map((a) => (
            <AlertRow key={a.id} alert={a} />
          ))}
        </>
      )}
      {others.length > 0 && (
        <>
          <h3 className={styles.groupTitle}>Следени</h3>
          {others.map((a) => (
            <AlertRow key={a.id} alert={a} />
          ))}
        </>
      )}
    </div>
  )
}

export default function DashboardPage() {
  const { user } = useAuth()
  const [searchParams, setSearchParams] = useSearchParams()
  const tab = searchParams.get('tab') === 'alerts' ? 'alerts' : 'favourites'
  const { data: favourites } = useQuery({ queryKey: ['me', 'favourites', 'list'], queryFn: fetchFavourites })
  const { data: alerts } = useQuery({ queryKey: ['me', 'alerts'], queryFn: fetchAlerts })

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Мој профил' }]}
        title={`Здраво, ${user?.firstName ?? ''}`}
        description="Вашите омилени производи и известувања за цени на едно место."
      />
      <div className={styles.tabs} role="tablist">
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'favourites'}
          className={tab === 'favourites' ? styles.tabActive : undefined}
          onClick={() => setSearchParams({})}
        >
          <Heart size={17} /> Омилени
          {favourites && <span className={styles.tabCount}>{favourites.length}</span>}
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={tab === 'alerts'}
          className={tab === 'alerts' ? styles.tabActive : undefined}
          onClick={() => setSearchParams({ tab: 'alerts' })}
        >
          <Bell size={17} /> Известувања за цени
          {alerts && <span className={styles.tabCount}>{alerts.length}</span>}
        </button>
      </div>
      <div className={styles.panel}>
        {tab === 'favourites' ? <FavouritesTab /> : <AlertsTab />}
      </div>
      {tab === 'alerts' && alerts?.length > 0 && (
        <p className={styles.hint}>
          Ги проверуваме {countLabel(alerts.filter((a) => a.active).length, 'активно известување', 'активни известувања')} по
          секое ноќно ажурирање на цените.
        </p>
      )}
    </div>
  )
}

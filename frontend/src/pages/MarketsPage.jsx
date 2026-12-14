import { ArrowRight, BadgePercent, Clock, ExternalLink, Package } from 'lucide-react'
import { Link } from 'react-router-dom'
import { ErrorState, Skeleton } from '@/components/common/Feedback'
import { MarketMark } from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import { useMarkets } from '@/hooks/useCatalog'
import { formatNumber, formatRelative } from '@/utils/format'
import styles from './MarketsPage.module.css'

export default function MarketsPage() {
  const { data, isLoading, isError, refetch } = useMarkets()

  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'Маркети' }]}
        title="Маркети"
        description="Цените ги преземаме секоја ноќ од јавно објавените ценовници на маркетите."
      />
      {isError && <ErrorState onRetry={refetch} />}
      <div className={styles.grid}>
        {isLoading && Array.from({ length: 4 }, (_, i) => <Skeleton key={i} height={276} radius={24} />)}
        {data?.map((m) => (
          <article key={m.id} className={styles.card} style={{ '--brand': m.brandColor }}>
            <div className={styles.band} />
            <div className={styles.top}>
              <MarketMark market={m} size={64} />
              <div className={styles.heading}>
                <h2>{m.name}</h2>
                <p className={styles.updated} title="Последно ажурирање на цените">
                  <Clock size={14} aria-hidden="true" />
                  <span className="visually-hidden">Ажурирано </span>
                  {m.lastUpdated ? formatRelative(m.lastUpdated) : 'Сè уште не е ажурирано'}
                </p>
              </div>
            </div>
            <dl className={styles.facts}>
              <div>
                <dt>
                  <Package size={14} /> Производи
                </dt>
                <dd className="tabular">{formatNumber(m.productCount)}</dd>
              </div>
              <div>
                <dt>
                  <BadgePercent size={14} /> На акција
                </dt>
                <dd className="tabular">{formatNumber(m.promotionCount)}</dd>
              </div>
            </dl>
            <div className={styles.actions}>
              <Link to={`/markets/${m.slug}`} className={`btn btn-primary ${styles.primary}`}>
                Производи <ArrowRight size={16} />
              </Link>
              {m.websiteUrl && (
                <a
                  href={m.websiteUrl}
                  target="_blank"
                  rel="noreferrer"
                  className="btn btn-outline btn-icon"
                  title="Веб-страна"
                  aria-label={`Веб-страна на ${m.name}`}
                >
                  <ExternalLink size={17} />
                </a>
              )}
            </div>
          </article>
        ))}
      </div>
    </div>
  )
}

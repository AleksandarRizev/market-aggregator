import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { CircleAlert, CircleCheck, Clock, LoaderCircle, RefreshCw } from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { fetchScrapeLogs, triggerScrape } from '@/api/admin'
import { errorMessage } from '@/api/client'
import { ErrorState, Skeleton } from '@/components/common/Feedback'
import MarketBadge, { MarketMark } from '@/components/common/MarketBadge'
import { toast } from '@/store/toastStore'
import { formatDateTime, formatDuration, formatNumber, formatRelative } from '@/utils/format'
import styles from './Admin.module.css'

export function StatusBadge({ status }) {
  if (status === 'SUCCESS') {
    return (
      <span className={`${styles.status} ${styles.success}`}>
        <CircleCheck size={13} /> Успешно
      </span>
    )
  }
  if (status === 'FAILED') {
    return (
      <span className={`${styles.status} ${styles.failed}`}>
        <CircleAlert size={13} /> Неуспешно
      </span>
    )
  }
  return (
    <span className={`${styles.status} ${styles.running}`}>
      <LoaderCircle size={13} className={styles.spin} /> Во тек
    </span>
  )
}

export function MarketScrapeCards({ stats }) {
  const queryClient = useQueryClient()
  const trigger = useMutation({
    mutationFn: triggerScrape,
    onSuccess: (data) => {
      toast.success('Ажурирањето започна', `Маркети: ${data.markets.join(', ')}`)
      queryClient.invalidateQueries({ queryKey: ['admin'] })
    },
    onError: (e) => toast.error('Не може да се започне', errorMessage(e)),
  })

  return (
    <div className={styles.marketsHead}>
      <div className={styles.marketGrid}>
        {stats.markets.map((m) => {
          const run = m.lastRun
          return (
            <article key={m.market.id} className={styles.marketCard}>
              <div className={styles.marketTop}>
                <MarketMark market={m.market} size={40} />
                <strong>{m.market.name}</strong>
              </div>
              <dl className={styles.marketFacts}>
                <div>
                  <dt>Понуди</dt>
                  <dd className="tabular">{formatNumber(m.offerCount)}</dd>
                </div>
                <div>
                  <dt>Последно успешно</dt>
                  <dd>{m.lastSuccessAt ? formatRelative(m.lastSuccessAt) : 'никогаш'}</dd>
                </div>
              </dl>
              {run && (
                <div className={styles.lastRun}>
                  <StatusBadge status={m.running ? 'RUNNING' : run.status} />
                  <span>
                    <Clock size={12} /> {formatRelative(run.startedAt)}
                    {run.durationMs != null && ` · ${formatDuration(run.durationMs)}`}
                  </span>
                </div>
              )}
              {run?.status === 'FAILED' && !m.running && <p className={styles.error}>{run.errorMessage}</p>}
              <button
                type="button"
                className="btn btn-outline btn-sm"
                disabled={m.running || trigger.isPending}
                onClick={() => trigger.mutate(m.market.slug)}
              >
                <RefreshCw size={15} className={m.running ? styles.spin : undefined} />
                {m.running ? 'Се ажурира...' : 'Ажурирај сега'}
              </button>
            </article>
          )
        })}
      </div>
    </div>
  )
}

export function ScrapeLogTable({ running }) {
  const [page, setPage] = useState(0)
  const { data, isLoading, isError, refetch } = useQuery({
    queryKey: ['admin', 'logs', page],
    queryFn: () => fetchScrapeLogs({ page, size: 12 }),
    refetchInterval: running ? 3000 : false,
    placeholderData: (previous) => previous,
  })

  const wasRunning = useRef(running)
  useEffect(() => {
    if (wasRunning.current && !running) refetch()
    wasRunning.current = running
  }, [running, refetch])

  if (isError) return <ErrorState onRetry={refetch} />
  if (isLoading) return <Skeleton height={320} radius={16} />

  return (
    <div className={styles.tableCard}>
      <div className="scroll-x">
        <table className={styles.table}>
          <thead>
            <tr>
              <th>Маркет</th>
              <th>Започнато</th>
              <th>Траење</th>
              <th>Статус</th>
              <th className={styles.num}>Производи</th>
              <th className={styles.num}>Нови</th>
              <th className={styles.num}>Промени</th>
              <th>Иницирано</th>
            </tr>
          </thead>
          <tbody>
            {data.content.map((log) => (
              <tr key={log.id}>
                <td>
                  <MarketBadge market={log.market} />
                </td>
                <td className="tabular">{formatDateTime(log.startedAt)}</td>
                <td className="tabular">{formatDuration(log.durationMs)}</td>
                <td>
                  <StatusBadge status={log.status} />
                  {log.errorMessage && (
                    <p className={styles.logError} title={log.errorMessage}>
                      {log.errorMessage}
                    </p>
                  )}
                </td>
                <td className={`${styles.num} tabular`}>{formatNumber(log.productsScraped)}</td>
                <td className={`${styles.num} tabular`}>{formatNumber(log.productsCreated)}</td>
                <td className={`${styles.num} tabular`}>{formatNumber(log.pricesChanged)}</td>
                <td>{log.triggerType === 'MANUAL' ? 'Рачно' : 'Автоматски'}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
      {data.totalPages > 1 && (
        <div className={styles.pager}>
          <button type="button" className="btn btn-ghost btn-sm" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
            Претходна
          </button>
          <span>
            {page + 1} / {data.totalPages}
          </span>
          <button type="button" className="btn btn-ghost btn-sm" disabled={data.last} onClick={() => setPage((p) => p + 1)}>
            Следна
          </button>
        </div>
      )}
    </div>
  )
}

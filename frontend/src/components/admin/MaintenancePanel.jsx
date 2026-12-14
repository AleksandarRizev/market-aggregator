import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Image, Link2, Pause, Play, ScanSearch } from 'lucide-react'
import { useState } from 'react'
import { fetchImageStatus, rematchProducts, startImageSearch, stopImageSearch } from '@/api/admin'
import { errorMessage } from '@/api/client'
import { Spinner } from '@/components/common/Feedback'
import { toast } from '@/store/toastStore'
import { formatDuration, formatNumber, formatRelative } from '@/utils/format'
import styles from './Admin.module.css'

function MatchingCard() {
  const queryClient = useQueryClient()
  const [report, setReport] = useState(null)
  const run = useMutation({
    mutationFn: rematchProducts,
    onSuccess: (data) => {
      setReport(data)
      if (!data.dryRun) {
        toast.success('Производите се поврзани', `${formatNumber(data.merges)} спојувања, ${formatNumber(data.splits)} раздвојувања`)
        queryClient.invalidateQueries()
      }
    },
    onError: (e) => toast.error('Поврзувањето не успеа', errorMessage(e)),
  })

  return (
    <article className={styles.toolCard}>
      <div className={styles.toolHead}>
        <span className={styles.statIcon}>
          <Link2 size={18} />
        </span>
        <div>
          <h3>Поврзување на производи</h3>
          <p>
            Го пронаоѓа истиот производ кој различни маркети го продаваат под различно име, и ги раздвојува понудите
            што не одговараат (различно пакување или повеќекратно различна цена). Се извршува автоматски по секое
            ажурирање.
          </p>
        </div>
      </div>
      <div className={styles.toolActions}>
        <button type="button" className="btn btn-outline btn-sm" disabled={run.isPending} onClick={() => run.mutate(true)}>
          <ScanSearch size={15} /> Пробно (без промени)
        </button>
        <button type="button" className="btn btn-primary btn-sm" disabled={run.isPending} onClick={() => run.mutate(false)}>
          {run.isPending ? <Spinner size={14} /> : <Link2 size={15} />} Поврзи сега
        </button>
      </div>
      {report && (
        <div className={styles.report}>
          <p>
            <strong>
              {report.dryRun ? 'Пробно: ' : ''}
              {formatNumber(report.merges)} спојувања, {formatNumber(report.splits)} раздвојувања
            </strong>{' '}
            · {formatNumber(report.productsBefore)} → {formatNumber(report.productsAfter)} производи ·{' '}
            {formatDuration(report.durationMs)}
          </p>
          {report.dryRun && report.splitSamples?.length > 0 && (
            <>
              <p className={styles.reportHint}>
                Понуди што ќе се одвојат (различно пакување или цена) - лево останува, десно се одвојува:
              </p>
              <ul className={styles.samples}>
                {report.splitSamples.slice(0, 40).map((s) => (
                  <li key={s.productId}>
                    <span className={styles.sampleScore}>#{s.productId}</span>
                    <span>
                      {s.keptNames.join(' / ')} <em>≠</em> {s.removedNames.join(' / ')}
                    </span>
                  </li>
                ))}
              </ul>
            </>
          )}
          {report.dryRun && report.samples.length > 0 && (
            <>
              <p className={styles.reportHint}>Спојувања најблиску до прагот на сличност (за проверка):</p>
              <ul className={styles.samples}>
                {report.samples.slice(0, 40).map((s) => (
                  <li key={s.targetId}>
                    <span className={styles.sampleScore}>{s.score.toFixed(2)}</span>
                    <span>
                      {s.targetName} <em>и</em> {s.otherNames.join(' / ')}
                    </span>
                  </li>
                ))}
              </ul>
            </>
          )}
        </div>
      )}
    </article>
  )
}

function ImagesCard() {
  const queryClient = useQueryClient()
  const { data: status } = useQuery({
    queryKey: ['admin', 'images'],
    queryFn: fetchImageStatus,
    refetchInterval: (query) => (query.state.data?.running ? 3000 : 30_000),
  })
  const start = useMutation({
    mutationFn: () => startImageSearch(),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'images'] }),
    onError: (e) => toast.error('Не може да се започне', errorMessage(e)),
  })
  const stop = useMutation({
    mutationFn: stopImageSearch,
    onSuccess: () => queryClient.invalidateQueries({ queryKey: ['admin', 'images'] }),
  })

  const listed = (status?.withImage ?? 0) + (status?.withoutImage ?? 0)
  const coverage = listed ? Math.round(((status?.withImage ?? 0) / listed) * 100) : 0
  const jobProgress = status?.total ? Math.round((status.processed / status.total) * 100) : 0

  return (
    <article className={styles.toolCard}>
      <div className={styles.toolHead}>
        <span className={styles.statIcon}>
          <Image size={18} />
        </span>
        <div>
          <h3>Слики на производи</h3>
          <p>
            За производите без слика се зема првиот резултат од пребарување слики. Сликите поставени рачно не се
            менуваат.
          </p>
        </div>
      </div>
      <div className={styles.coverage}>
        <div className={styles.coverageHead}>
          <span>Покриеност</span>
          <strong className="tabular">
            {formatNumber(status?.withImage ?? 0)} / {formatNumber(listed)} ({coverage}%)
          </strong>
        </div>
        <div className={styles.progress}>
          <span style={{ width: `${coverage}%` }} />
        </div>
      </div>
      {status?.running && (
        <div className={styles.coverage}>
          <div className={styles.coverageHead}>
            <span>
              <Spinner size={12} /> Пребарување во тек
            </span>
            <strong className="tabular">
              {formatNumber(status.processed)} / {formatNumber(status.total)} · пронајдени {formatNumber(status.found)}
            </strong>
          </div>
          <div className={styles.progress}>
            <span className={styles.progressJob} style={{ width: `${jobProgress}%` }} />
          </div>
        </div>
      )}
      {!status?.running && status?.finishedAt && (
        <p className={styles.reportHint}>
          Последно пребарување {formatRelative(status.finishedAt)}: {formatNumber(status.found)} од{' '}
          {formatNumber(status.processed)} пронајдени.{status.lastError ? ` ${status.lastError}` : ''}
        </p>
      )}
      <div className={styles.toolActions}>
        {status?.running ? (
          <button type="button" className="btn btn-outline btn-sm" onClick={() => stop.mutate()}>
            <Pause size={15} /> Запри
          </button>
        ) : (
          <button
            type="button"
            className="btn btn-primary btn-sm"
            disabled={start.isPending || !status?.withoutImage}
            onClick={() => start.mutate()}
          >
            <Play size={15} /> Пронајди слики ({formatNumber(status?.withoutImage ?? 0)})
          </button>
        )}
      </div>
    </article>
  )
}

export default function MaintenancePanel() {
  return (
    <div className={styles.tools}>
      <MatchingCard />
      <ImagesCard />
    </div>
  )
}

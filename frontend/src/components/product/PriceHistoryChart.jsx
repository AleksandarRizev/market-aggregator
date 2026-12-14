import { useQuery } from '@tanstack/react-query'
import { ChartLine } from 'lucide-react'
import { useMemo, useState } from 'react'
import { CartesianGrid, Line, LineChart, ResponsiveContainer, Tooltip, XAxis, YAxis } from 'recharts'
import { fetchPriceHistory } from '@/api/products'
import { EmptyState, ErrorState, Skeleton } from '@/components/common/Feedback'
import { formatDate, formatPrice, formatShortDate } from '@/utils/format'
import styles from './PriceHistoryChart.module.css'

const MIN_SPAN_MS = 12 * 60 * 60 * 1000

const PERIODS = [
  { days: 30, label: '30 дена' },
  { days: 60, label: '60 дена' },
  { days: 90, label: '90 дена' },
]

function buildRows(series) {
  const times = [...new Set(series.flatMap((s) => s.points.map((p) => new Date(p.date).getTime())))].sort((a, b) => a - b)
  const cursors = series.map(() => 0)
  const last = series.map(() => undefined)
  return times.map((t) => {
    const row = { t }
    series.forEach((s, i) => {
      while (cursors[i] < s.points.length && new Date(s.points[cursors[i]].date).getTime() <= t) {
        last[i] = Number(s.points[cursors[i]].price)
        cursors[i] += 1
      }
      row[s.market.slug] = last[i]
    })
    return row
  })
}

function ChartTooltip({ active, payload, label, series }) {
  if (!active || !payload?.length) return null
  const rows = payload
    .filter((p) => p.value !== undefined)
    .map((p) => ({ ...p, market: series.find((s) => s.market.slug === p.dataKey)?.market }))
    .sort((a, b) => a.value - b.value)
  return (
    <div className={styles.tooltip}>
      <p className={styles.tooltipDate}>{formatDate(label)}</p>
      {rows.map((row) => (
        <div key={row.dataKey} className={styles.tooltipRow}>
          <span className={styles.lineKey} style={{ background: row.color }} />
          <strong className="tabular">{formatPrice(row.value)}</strong>
          <span>{row.market?.name}</span>
        </div>
      ))}
    </div>
  )
}

export default function PriceHistoryChart({ productId }) {
  const [days, setDays] = useState(30)
  const { data, isLoading, isError, isFetching, isPlaceholderData, refetch } = useQuery({
    queryKey: ['product', productId, 'history', days],
    queryFn: () => fetchPriceHistory(productId, days),
    placeholderData: (previous) => previous,
  })

  const series = useMemo(() => data?.series ?? [], [data])
  const rows = useMemo(() => buildRows(series), [series])
  const changes = series.reduce((sum, s) => sum + Math.max(0, s.points.length - 2), 0)
  const firstRecorded = rows.length ? rows[0].t : null
  const to = data ? new Date(data.to).getTime() : 0
  const from = data ? new Date(data.from).getTime() : 0
  const domainStart = firstRecorded ? Math.max(from, firstRecorded) : from
  const tooShort = to - domainStart < MIN_SPAN_MS

  return (
    <div className={styles.card}>
      <div className={styles.controls}>
        <div className={styles.segmented} role="tablist" aria-label="Период">
          {PERIODS.map((p) => (
            <button
              key={p.days}
              type="button"
              role="tab"
              aria-selected={days === p.days}
              className={days === p.days ? styles.segActive : undefined}
              onClick={() => setDays(p.days)}
            >
              {p.label}
            </button>
          ))}
        </div>
        {series.length > 0 && (
          <ul className={styles.legend} aria-label="Легенда">
            {series.map((s) => {
              const current = s.points.at(-1)?.price
              return (
                <li key={s.market.slug}>
                  <span className={styles.lineKey} style={{ background: s.market.brandColor }} />
                  <span>{s.market.name}</span>
                  <strong className="tabular">{formatPrice(current)}</strong>
                </li>
              )
            })}
          </ul>
        )}
      </div>

      {isError ? (
        <ErrorState onRetry={refetch} />
      ) : isLoading ? (
        <Skeleton height={300} radius={14} />
      ) : series.length === 0 ? (
        <EmptyState icon={ChartLine} compact title="Нема историја на цени" description="Историјата ќе се појави по следното ажурирање." />
      ) : tooShort ? (
        <EmptyState
          icon={ChartLine}
          compact
          title={`Следењето започна ${formatDate(firstRecorded)}`}
          description="Цените се бележат секоја ноќ во 02:00. Графиконот ќе се исцрта штом се соберат цени од неколку ажурирања."
        />
      ) : (
        <div className={`${styles.chart} ${isFetching && isPlaceholderData ? styles.refreshing : ''}`}>
          <ResponsiveContainer width="100%" height={300}>
            <LineChart data={rows} margin={{ top: 12, right: 28, bottom: 0, left: 4 }}>
              <CartesianGrid vertical={false} stroke="var(--line)" strokeWidth={1} />
              <XAxis
                dataKey="t"
                type="number"
                scale="time"
                domain={[domainStart, to]}
                tickFormatter={formatShortDate}
                tick={{ fill: 'var(--muted)', fontSize: 12 }}
                axisLine={{ stroke: 'var(--line-strong)' }}
                tickLine={false}
                minTickGap={36}
              />
              <YAxis
                tickFormatter={(v) => formatPrice(v, { suffix: false })}
                tick={{ fill: 'var(--muted)', fontSize: 12 }}
                axisLine={false}
                tickLine={false}
                width={56}
                domain={[(min) => Math.max(0, Math.floor(min * 0.9)), (max) => Math.ceil(max * 1.08)]}
                allowDecimals={false}
              />
              <Tooltip
                content={<ChartTooltip series={series} />}
                cursor={{ stroke: 'var(--faint)', strokeWidth: 1 }}
              />
              {series.map((s) => (
                <Line
                  key={s.market.slug}
                  type="stepAfter"
                  dataKey={s.market.slug}
                  name={s.market.name}
                  stroke={s.market.brandColor}
                  strokeWidth={2}
                  strokeLinejoin="round"
                  strokeLinecap="round"
                  dot={false}
                  activeDot={{ r: 5, strokeWidth: 2, stroke: 'var(--surface)' }}
                  connectNulls
                  isAnimationActive={false}
                />
              ))}
            </LineChart>
          </ResponsiveContainer>
        </div>
      )}

      {!isLoading && series.length > 0 && !tooShort && (
        <p className={styles.note}>
          {changes === 0
            ? `Цената не е променета од ${formatDate(firstRecorded)}, кога започна следењето.`
            : `Забележани ${changes} промени на цената во избраниот период.`}
        </p>
      )}
    </div>
  )
}

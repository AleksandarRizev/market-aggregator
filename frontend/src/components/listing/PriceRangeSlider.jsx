import { useState } from 'react'
import { formatNumber } from '@/utils/format'
import styles from './PriceRangeSlider.module.css'

export default function PriceRangeSlider({ min = 0, max = 3000, step = 10, value, onChange }) {
  const [low, setLow] = useState(value?.[0] ?? min)
  const [high, setHigh] = useState(value?.[1] ?? max)

  const commit = (l = low, h = high) => {
    const lo = Math.max(min, Math.min(l, h))
    const hi = Math.min(max, Math.max(l, h))
    onChange?.([lo === min ? null : lo, hi === max ? null : hi])
  }

  const pct = (v) => ((v - min) / (max - min)) * 100

  return (
    <div className={styles.wrap}>
      <div className={styles.track}>
        <span className={styles.range} style={{ left: `${pct(low)}%`, right: `${100 - pct(high)}%` }} />
        <input
          type="range"
          min={min}
          max={max}
          step={step}
          value={low}
          onChange={(e) => setLow(Math.min(Number(e.target.value), high - step))}
          onMouseUp={() => commit()}
          onTouchEnd={() => commit()}
          onKeyUp={() => commit()}
          aria-label="Минимална цена"
        />
        <input
          type="range"
          min={min}
          max={max}
          step={step}
          value={high}
          onChange={(e) => setHigh(Math.max(Number(e.target.value), low + step))}
          onMouseUp={() => commit()}
          onTouchEnd={() => commit()}
          onKeyUp={() => commit()}
          aria-label="Максимална цена"
        />
      </div>
      <div className={styles.inputs}>
        <label>
          <span>Од</span>
          <input
            type="number"
            className="input"
            min={min}
            max={max}
            value={low}
            onChange={(e) => setLow(Number(e.target.value))}
            onBlur={() => commit()}
            onKeyDown={(e) => e.key === 'Enter' && commit()}
          />
        </label>
        <span className={styles.dash}>-</span>
        <label>
          <span>До</span>
          <input
            type="number"
            className="input"
            min={min}
            max={max}
            value={high}
            onChange={(e) => setHigh(Number(e.target.value))}
            onBlur={() => commit()}
            onKeyDown={(e) => e.key === 'Enter' && commit()}
          />
        </label>
      </div>
      <p className={styles.hint}>
        {formatNumber(low)} - {high >= max ? `${formatNumber(max)}+` : formatNumber(high)} ден.
      </p>
    </div>
  )
}

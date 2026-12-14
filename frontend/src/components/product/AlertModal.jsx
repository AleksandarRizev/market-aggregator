import { useMutation, useQueryClient } from '@tanstack/react-query'
import { BellRing } from 'lucide-react'
import { useState } from 'react'
import { createAlert } from '@/api/alerts'
import { errorMessage } from '@/api/client'
import Modal from '@/components/common/Modal'
import { toast } from '@/store/toastStore'
import { formatPrice } from '@/utils/format'
import styles from './AlertModal.module.css'

function suggestTarget(minPrice) {
  if (!minPrice) return ''
  return String(Math.max(1, Math.floor(Number(minPrice) * 0.9)))
}

export default function AlertModal({ open, onClose, product, offers = [] }) {
  const queryClient = useQueryClient()
  const [target, setTarget] = useState(() => suggestTarget(product?.minPrice))
  const [marketId, setMarketId] = useState('')
  const [error, setError] = useState(null)

  const markets = offers.filter((o) => o.available).map((o) => ({ ...o.market, price: o.currentPrice }))

  const mutation = useMutation({
    mutationFn: createAlert,
    onSuccess: (alert) => {
      queryClient.invalidateQueries({ queryKey: ['me', 'alerts'] })
      queryClient.invalidateQueries({ queryKey: ['me', 'notifications'] })
      if (alert.triggeredAt) {
        toast.success('Цената е веќе постигната', `${product.name} е достапен за ${formatPrice(alert.triggeredPrice)}.`)
      } else {
        toast.success('Известувањето е поставено', `Ќе ве известиме кога цената ќе падне под ${formatPrice(alert.targetPrice)}.`)
      }
      onClose()
    },
    onError: (e) => setError(errorMessage(e)),
  })

  const submit = (e) => {
    e.preventDefault()
    const value = Number(String(target).replace(',', '.'))
    if (!value || value <= 0) {
      setError('Внесете валидна целна цена.')
      return
    }
    setError(null)
    mutation.mutate({ productId: product.id, marketId: marketId ? Number(marketId) : null, targetPrice: value })
  }

  const selectedPrice = marketId ? markets.find((m) => String(m.id) === marketId)?.price : product?.minPrice

  return (
    <Modal
      open={open}
      onClose={onClose}
      title="Известување за цена"
      description="Ќе добиете известување штом цената падне до вашата целна цена."
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Откажи
          </button>
          <button type="submit" form="alert-form" className="btn btn-primary" disabled={mutation.isPending}>
            <BellRing size={17} /> {mutation.isPending ? 'Се зачувува...' : 'Постави известување'}
          </button>
        </>
      }
    >
      <form id="alert-form" className={styles.form} onSubmit={submit}>
        <div className={styles.product}>
          <span>{product?.name}</span>
          <strong className="tabular">Сега: {formatPrice(selectedPrice)}</strong>
        </div>

        <label className="field">
          <span className="field-label">Целна цена (ден.)</span>
          <div className={styles.priceInput}>
            <input
              className={`input ${error ? 'has-error' : ''}`}
              type="number"
              min="1"
              step="1"
              inputMode="decimal"
              value={target}
              onChange={(e) => setTarget(e.target.value)}
              autoFocus
            />
            <span>ден.</span>
          </div>
        </label>

        <div className={styles.quick}>
          {[5, 10, 20].map((pct) => (
            <button
              key={pct}
              type="button"
              className="btn btn-outline btn-sm"
              onClick={() => setTarget(String(Math.max(1, Math.floor(Number(selectedPrice) * (1 - pct / 100)))))}
            >
              -{pct}%
            </button>
          ))}
        </div>

        <label className="field">
          <span className="field-label">Маркет</span>
          <select className="select" value={marketId} onChange={(e) => setMarketId(e.target.value)}>
            <option value="">Било кој маркет</option>
            {markets.map((m) => (
              <option key={m.id} value={m.id}>
                {m.name} ({formatPrice(m.price)})
              </option>
            ))}
          </select>
        </label>

        {error && <p className="field-error">{error}</p>}
      </form>
    </Modal>
  )
}

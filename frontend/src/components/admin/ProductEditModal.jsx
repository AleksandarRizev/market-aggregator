import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { Link2, Search, Unlink } from 'lucide-react'
import { useState } from 'react'
import { detachOffer, fetchAdminProducts, mergeProducts, updateProduct } from '@/api/admin'
import { errorMessage } from '@/api/client'
import { fetchProduct } from '@/api/products'
import { Skeleton } from '@/components/common/Feedback'
import MarketBadge from '@/components/common/MarketBadge'
import Modal from '@/components/common/Modal'
import ProductImage from '@/components/common/ProductImage'
import { useCategories } from '@/hooks/useCatalog'
import { useDebounce } from '@/hooks/useDebounce'
import { toast } from '@/store/toastStore'
import { formatPrice } from '@/utils/format'
import styles from './Admin.module.css'

function MergeTool({ product, onMerged }) {
  const [text, setText] = useState('')
  const debounced = useDebounce(text.trim(), 300)
  const { data, isFetching } = useQuery({
    queryKey: ['admin', 'merge-search', debounced],
    queryFn: () => fetchAdminProducts({ search: debounced, size: 6 }),
    enabled: debounced.length >= 2,
  })
  const merge = useMutation({
    mutationFn: (sourceId) => mergeProducts(product.id, sourceId),
    onSuccess: (merged) => {
      toast.success('Производите се споени', merged.name)
      onMerged(merged)
      setText('')
    },
    onError: (e) => toast.error('Спојувањето не успеа', errorMessage(e)),
  })
  const candidates = (data?.content ?? []).filter((p) => p.id !== product.id)

  return (
    <div className={styles.merge}>
      <p className={styles.mergeHint}>
        Ако истиот производ во друг маркет е заведен под друго име, пронајдете го и спојте го со овој. Сите понуди,
        омилени и известувања ќе се преместат тука.
      </p>
      <div className={styles.mergeSearch}>
        <Search size={16} />
        <input className="input" placeholder="Пребарај производ за спојување..." value={text} onChange={(e) => setText(e.target.value)} />
      </div>
      {isFetching && <Skeleton height={48} radius={10} />}
      {candidates.map((c) => (
        <div key={c.id} className={styles.mergeRow}>
          <ProductImage name={c.name} imageUrl={c.imageUrl} category={c.category} size="sm" className={styles.mergeImg} />
          <div className={styles.mergeText}>
            <strong>{c.name}</strong>
            <span>{c.offers.map((o) => `${o.market.name} ${formatPrice(o.price)}`).join(' · ')}</span>
          </div>
          <button type="button" className="btn btn-outline btn-sm" disabled={merge.isPending} onClick={() => merge.mutate(c.id)}>
            <Link2 size={15} /> Спои
          </button>
        </div>
      ))}
    </div>
  )
}

export default function ProductEditModal({ productId, onClose }) {
  const queryClient = useQueryClient()
  const { data: categories = [] } = useCategories()
  const { data: product, isLoading } = useQuery({
    queryKey: ['product', productId],
    queryFn: () => fetchProduct(productId),
  })
  const [form, setForm] = useState(null)

  if (product && form === null) {
    setForm({
      name: product.name ?? '',
      brand: product.brand ?? '',
      imageUrl: product.imageUrl ?? '',
      description: product.description ?? '',
      barcode: product.barcode ?? '',
      categoryId: product.category?.id ?? '',
    })
  }

  const refresh = (updated) => {
    queryClient.setQueryData(['product', updated.id], updated)
    queryClient.invalidateQueries({ queryKey: ['admin'] })
    queryClient.invalidateQueries({ queryKey: ['product', productId] })
  }

  const save = useMutation({
    mutationFn: () =>
      updateProduct(productId, {
        ...form,
        categoryId: form.categoryId && Number(form.categoryId) !== product.category?.id ? Number(form.categoryId) : null,
      }),
    onSuccess: (updated) => {
      refresh(updated)
      toast.success('Производот е зачуван')
      onClose()
    },
    onError: (e) => toast.error('Не е зачувано', errorMessage(e)),
  })

  const detach = useMutation({
    mutationFn: detachOffer,
    onSuccess: (created) => {
      queryClient.invalidateQueries({ queryKey: ['product', productId] })
      queryClient.invalidateQueries({ queryKey: ['admin'] })
      toast.success('Понудата е одвоена', `Нов производ: ${created.name}`)
    },
    onError: (e) => toast.error('Не може да се одвои', errorMessage(e)),
  })

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  return (
    <Modal
      open
      onClose={onClose}
      width={760}
      title="Уреди производ"
      description={product ? `ID ${product.id} · ${product.slug}` : null}
      footer={
        <>
          <button type="button" className="btn btn-ghost" onClick={onClose}>
            Откажи
          </button>
          <button type="button" className="btn btn-primary" disabled={!form || save.isPending} onClick={() => save.mutate()}>
            {save.isPending ? 'Се зачувува...' : 'Зачувај'}
          </button>
        </>
      }
    >
      {isLoading || !form ? (
        <Skeleton height={380} radius={16} />
      ) : (
        <div className={styles.editor}>
          <div className={styles.editorTop}>
            <div className={styles.preview}>
              <ProductImage name={form.name} imageUrl={form.imageUrl || null} category={product.category} />
            </div>
            <div className={styles.fields}>
              <label className="field">
                <span className="field-label">Име</span>
                <input className="input" value={form.name} onChange={set('name')} />
              </label>
              <div className={styles.fieldRow}>
                <label className="field">
                  <span className="field-label">Бренд</span>
                  <input className="input" value={form.brand} onChange={set('brand')} />
                </label>
                <label className="field">
                  <span className="field-label">Баркод</span>
                  <input className="input" value={form.barcode} onChange={set('barcode')} />
                </label>
              </div>
              <label className="field">
                <span className="field-label">Линк до слика</span>
                <input className="input" placeholder="https://..." value={form.imageUrl} onChange={set('imageUrl')} />
              </label>
              <label className="field">
                <span className="field-label">Категорија</span>
                <select className="select" value={form.categoryId} onChange={set('categoryId')}>
                  {!form.categoryId && (
                    <option value="" disabled>
                      Без категорија - изберете
                    </option>
                  )}
                  {form.categoryId &&
                    product.category &&
                    !categories.some((c) => c.children.some((sub) => String(sub.id) === String(form.categoryId))) && (
                      <option value={product.category.id}>{product.category.name}</option>
                    )}
                  {categories.map((c) => (
                    <optgroup key={c.id} label={c.name}>
                      {c.children.map((sub) => (
                        <option key={sub.id} value={sub.id}>
                          {sub.name}
                        </option>
                      ))}
                    </optgroup>
                  ))}
                </select>
              </label>
            </div>
          </div>
          <label className="field">
            <span className="field-label">Опис</span>
            <textarea className={`input ${styles.textarea}`} rows={3} value={form.description} onChange={set('description')} />
          </label>

          <h4 className={styles.subTitle}>Понуди ({product.offers.length})</h4>
          <ul className={styles.offerList}>
            {product.offers.map((o) => (
              <li key={o.marketProductId}>
                <MarketBadge market={o.market} />
                <span className={styles.offerName}>{o.marketProductName}</span>
                <strong className="tabular">{formatPrice(o.currentPrice)}</strong>
                {product.offers.length > 1 && (
                  <button
                    type="button"
                    className="btn btn-ghost btn-sm"
                    disabled={detach.isPending}
                    onClick={() => detach.mutate(o.marketProductId)}
                    title="Одвој ја понудата во посебен производ"
                  >
                    <Unlink size={14} /> Одвој
                  </button>
                )}
              </li>
            ))}
          </ul>

          <h4 className={styles.subTitle}>Поврзи со друг производ</h4>
          <MergeTool product={product} onMerged={refresh} />
        </div>
      )}
    </Modal>
  )
}

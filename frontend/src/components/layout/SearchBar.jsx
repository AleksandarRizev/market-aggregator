import { useQuery } from '@tanstack/react-query'
import { ArrowRight, Search, X } from 'lucide-react'
import { useEffect, useId, useRef, useState } from 'react'
import { useNavigate } from 'react-router-dom'
import { searchProducts } from '@/api/products'
import ProductImage from '@/components/common/ProductImage'
import { Spinner } from '@/components/common/Feedback'
import { useDebounce } from '@/hooks/useDebounce'
import { countLabel, formatPrice } from '@/utils/format'
import styles from './SearchBar.module.css'

export default function SearchBar({ size = 'md', autoFocus = false, onNavigate, placeholder }) {
  const [query, setQuery] = useState('')
  const [open, setOpen] = useState(false)
  const [active, setActive] = useState(-1)
  const debounced = useDebounce(query.trim(), 250)
  const navigate = useNavigate()
  const containerRef = useRef(null)
  const listId = useId()

  const { data, isFetching } = useQuery({
    queryKey: ['search-suggest', debounced],
    queryFn: () => searchProducts({ q: debounced, size: 6 }),
    enabled: debounced.length >= 2,
    staleTime: 60_000,
    placeholderData: (previous) => previous,
  })

  const suggestions = debounced.length >= 2 ? (data?.content ?? []) : []

  useEffect(() => {
    const onClick = (e) => {
      if (!containerRef.current?.contains(e.target)) setOpen(false)
    }
    document.addEventListener('mousedown', onClick)
    return () => document.removeEventListener('mousedown', onClick)
  }, [])

  const go = (path) => {
    setOpen(false)
    setActive(-1)
    onNavigate?.()
    navigate(path)
  }

  const submit = (e) => {
    e.preventDefault()
    if (active >= 0 && suggestions[active]) {
      go(`/products/${suggestions[active].id}`)
      return
    }
    if (query.trim()) go(`/search?q=${encodeURIComponent(query.trim())}`)
  }

  const onKeyDown = (e) => {
    if (!open || suggestions.length === 0) return
    if (e.key === 'ArrowDown') {
      e.preventDefault()
      setActive((i) => (i + 1) % (suggestions.length + 1))
    } else if (e.key === 'ArrowUp') {
      e.preventDefault()
      setActive((i) => (i <= 0 ? suggestions.length : i - 1))
    } else if (e.key === 'Escape') {
      setOpen(false)
    }
  }

  const showPanel = open && debounced.length >= 2

  return (
    <div className={`${styles.wrap} ${styles[size]}`} ref={containerRef}>
      <form className={styles.form} onSubmit={submit} role="search">
        <Search className={styles.icon} size={size === 'lg' ? 22 : 18} aria-hidden="true" />
        <input
          type="search"
          className={styles.input}
          placeholder={placeholder ?? 'Пребарајте производи, на пр. млеко, кафе, јајца...'}
          value={query}
          autoFocus={autoFocus}
          onChange={(e) => {
            setQuery(e.target.value)
            setOpen(true)
            setActive(-1)
          }}
          onFocus={() => setOpen(true)}
          onKeyDown={onKeyDown}
          aria-autocomplete="list"
          aria-controls={listId}
          aria-expanded={showPanel}
          aria-label="Пребарување производи"
        />
        {isFetching && debounced.length >= 2 && <Spinner size={16} />}
        {query && (
          <button type="button" className={styles.clear} onClick={() => setQuery('')} aria-label="Избриши">
            <X size={16} />
          </button>
        )}
        {size === 'lg' && (
          <button type="submit" className={`btn btn-accent ${styles.submit}`}>
            Пребарај
          </button>
        )}
      </form>

      {showPanel && (
        <div className={styles.panel} id={listId} role="listbox">
          {suggestions.length === 0 && !isFetching && (
            <div className={styles.none}>Нема производи за „{debounced}“</div>
          )}
          {suggestions.map((p, i) => (
            <button
              type="button"
              key={p.id}
              role="option"
              aria-selected={active === i}
              className={`${styles.item} ${active === i ? styles.active : ''}`}
              onMouseEnter={() => setActive(i)}
              onClick={() => go(`/products/${p.id}`)}
            >
              <ProductImage name={p.name} imageUrl={p.imageUrl} category={p.category} size="sm" className={styles.thumb} />
              <span className={styles.itemText}>
                <span className={styles.itemName}>{p.name}</span>
                <span className={styles.itemMeta}>
                  {p.category?.name} · {countLabel(p.offerCount, 'маркет', 'маркети')}
                </span>
              </span>
              <span className={`${styles.itemPrice} tabular`}>
                {p.offerCount > 1 && <small>од</small>} {formatPrice(p.minPrice)}
              </span>
            </button>
          ))}
          {suggestions.length > 0 && (
            <button
              type="button"
              className={`${styles.all} ${active === suggestions.length ? styles.active : ''}`}
              onClick={() => go(`/search?q=${encodeURIComponent(debounced)}`)}
            >
              Сите резултати за „{debounced}“
              <span className={styles.total}>{data?.totalElements ?? ''}</span>
              <ArrowRight size={16} />
            </button>
          )}
        </div>
      )}
    </div>
  )
}

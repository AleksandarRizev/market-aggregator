import { useCallback, useMemo } from 'react'
import { useSearchParams } from 'react-router-dom'

export function useListingParams() {
  const [searchParams, setSearchParams] = useSearchParams()

  const params = useMemo(
    () => ({
      q: searchParams.get('q') ?? '',
      category: searchParams.get('category') ?? '',
      market: searchParams.get('market') ?? '',
      minPrice: searchParams.get('minPrice') ?? '',
      maxPrice: searchParams.get('maxPrice') ?? '',
      promo: searchParams.get('promo') === 'true',
      allMarkets: searchParams.get('allMarkets') === 'true',
      sort: searchParams.get('sort') ?? '',
    }),
    [searchParams],
  )

  const markets = useMemo(() => (params.market ? params.market.split(',').filter(Boolean) : []), [params.market])

  const setParams = useCallback(
    (patch) => {
      setSearchParams(
        (current) => {
          const next = new URLSearchParams(current)
          Object.entries(patch).forEach(([key, value]) => {
            if (value === undefined || value === null || value === '' || value === false) next.delete(key)
            else next.set(key, String(value))
          })
          return next
        },
        { replace: true },
      )
    },
    [setSearchParams],
  )

  const setParam = useCallback((key, value) => setParams({ [key]: value }), [setParams])

  const toggleMarket = useCallback(
    (slug) => {
      const next = markets.includes(slug) ? markets.filter((m) => m !== slug) : [...markets, slug]
      setParams({ market: next.join(',') })
    },
    [markets, setParams],
  )

  const reset = useCallback(
    (keep = ['q']) => {
      setSearchParams(
        (current) => {
          const next = new URLSearchParams()
          keep.forEach((k) => current.get(k) && next.set(k, current.get(k)))
          return next
        },
        { replace: true },
      )
    },
    [setSearchParams],
  )

  const activeCount =
    markets.length + (params.minPrice ? 1 : 0) + (params.maxPrice ? 1 : 0) + (params.promo ? 1 : 0) +
    (params.allMarkets ? 1 : 0) + (params.category ? 1 : 0)

  return { params, markets, setParam, setParams, toggleMarket, reset, activeCount }
}

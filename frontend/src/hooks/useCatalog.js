import { useQuery } from '@tanstack/react-query'
import { fetchCategories } from '@/api/categories'
import { fetchMarkets } from '@/api/markets'

export function useCategories() {
  return useQuery({
    queryKey: ['categories'],
    queryFn: fetchCategories,
    staleTime: 10 * 60_000,
  })
}

export function useMarkets() {
  return useQuery({
    queryKey: ['markets'],
    queryFn: fetchMarkets,
    staleTime: 5 * 60_000,
  })
}

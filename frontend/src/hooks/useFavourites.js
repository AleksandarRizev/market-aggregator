import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { useCallback, useMemo } from 'react'
import { useNavigate } from 'react-router-dom'
import { addFavourite, fetchFavouriteIds, removeFavourite } from '@/api/favourites'
import { useAuthStore } from '@/store/authStore'
import { toast } from '@/store/toastStore'

export const FAVOURITE_IDS_KEY = ['me', 'favourites', 'ids']

export function useFavourites() {
  const queryClient = useQueryClient()
  const navigate = useNavigate()
  const isAuthenticated = useAuthStore((s) => s.status === 'authenticated')

  const { data: ids = [] } = useQuery({
    queryKey: FAVOURITE_IDS_KEY,
    queryFn: fetchFavouriteIds,
    enabled: isAuthenticated,
    staleTime: 60_000,
  })

  const idSet = useMemo(() => new Set(ids), [ids])

  const { mutate } = useMutation({
    mutationFn: ({ id, add }) => (add ? addFavourite(id) : removeFavourite(id)),
    onMutate: async ({ id, add }) => {
      await queryClient.cancelQueries({ queryKey: FAVOURITE_IDS_KEY })
      const previous = queryClient.getQueryData(FAVOURITE_IDS_KEY) ?? []
      queryClient.setQueryData(FAVOURITE_IDS_KEY, add ? [...previous, id] : previous.filter((x) => x !== id))
      return { previous }
    },
    onError: (_error, _vars, context) => {
      queryClient.setQueryData(FAVOURITE_IDS_KEY, context?.previous ?? [])
      toast.error('Омилените не се ажурирани', 'Обидете се повторно.')
    },
    onSuccess: (_data, { add, name }) => {
      if (add) toast.success('Додадено во омилени', name)
    },
    onSettled: () => {
      queryClient.invalidateQueries({ queryKey: ['me', 'favourites'] })
    },
  })

  const isFavourite = useCallback((id) => idSet.has(id), [idSet])

  const toggle = useCallback(
    (product) => {
      if (!isAuthenticated) {
        toast.info('Најавете се', 'За да зачувувате омилени производи потребна е најава.')
        navigate('/login', { state: { from: window.location.pathname } })
        return
      }
      mutate({ id: product.id, add: !idSet.has(product.id), name: product.name })
    },
    [isAuthenticated, idSet, mutate, navigate],
  )

  return { isFavourite, toggle }
}

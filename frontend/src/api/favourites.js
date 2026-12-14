import api from './client'

export const fetchFavourites = () => api.get('/favourites').then((r) => r.data)

export const fetchFavouriteIds = () => api.get('/favourites/ids').then((r) => r.data)

export const addFavourite = (productId) => api.post(`/favourites/${productId}`)

export const removeFavourite = (productId) => api.delete(`/favourites/${productId}`)

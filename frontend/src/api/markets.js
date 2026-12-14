import api from './client'
import { cleanParams } from './products'

export const fetchMarkets = () => api.get('/markets').then((r) => r.data)

export const fetchMarket = (idOrSlug) => api.get(`/markets/${idOrSlug}`).then((r) => r.data)

export const fetchMarketProducts = (idOrSlug, params) =>
  api.get(`/markets/${idOrSlug}/products`, { params: cleanParams(params) }).then((r) => r.data)

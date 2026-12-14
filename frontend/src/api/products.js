import api from './client'

export function cleanParams(params = {}) {
  return Object.fromEntries(
    Object.entries(params).filter(([, v]) => v !== undefined && v !== null && v !== '' && v !== false),
  )
}

export const fetchProducts = (params) =>
  api.get('/products', { params: cleanParams(params) }).then((r) => r.data)

export const searchProducts = (params) =>
  api.get('/products/search', { params: cleanParams(params) }).then((r) => r.data)

export const fetchMarketFacets = (params) =>
  api.get('/products/facets', { params: cleanParams(params) }).then((r) => r.data)

export const fetchPromotions = (params) =>
  api.get('/products/promotions', { params: cleanParams(params) }).then((r) => r.data)

export const fetchProduct = (id) => api.get(`/products/${id}`).then((r) => r.data)

export const fetchProductPrices = (id) => api.get(`/products/${id}/prices`).then((r) => r.data)

export const fetchPriceHistory = (id, days) =>
  api.get(`/products/${id}/price-history`, { params: { days } }).then((r) => r.data)

export const fetchRelated = (id, limit = 8) =>
  api.get(`/products/${id}/related`, { params: { limit } }).then((r) => r.data)

export const fetchPriceDrops = (limit = 12, days = 7) =>
  api.get('/products/price-drops', { params: { limit, days } }).then((r) => r.data)

export const fetchRecent = (limit = 12) =>
  api.get('/products/recent', { params: { limit } }).then((r) => r.data)

export const fetchStats = () => api.get('/stats').then((r) => r.data)

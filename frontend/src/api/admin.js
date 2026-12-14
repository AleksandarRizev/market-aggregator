import api from './client'
import { cleanParams } from './products'

export const fetchAdminStats = () => api.get('/admin/stats').then((r) => r.data)

export const fetchScrapeLogs = (params) =>
  api.get('/admin/scrape/logs', { params: cleanParams(params) }).then((r) => r.data)

export const fetchMarketScrapeLogs = (slug, params) =>
  api.get(`/admin/scrape/logs/${slug}`, { params: cleanParams(params) }).then((r) => r.data)

export const triggerScrape = (slug) => api.post(`/admin/scrape/${slug}`).then((r) => r.data)

export const fetchAdminProducts = (params) =>
  api.get('/admin/products', { params: cleanParams(params) }).then((r) => r.data)

export const updateProduct = (id, payload) => api.put(`/admin/products/${id}`, payload).then((r) => r.data)

export const mergeProducts = (targetId, sourceProductId) =>
  api.post(`/admin/products/${targetId}/merge`, { sourceProductId }).then((r) => r.data)

export const detachOffer = (marketProductId) =>
  api.post(`/admin/market-products/${marketProductId}/detach`).then((r) => r.data)

export const reclassifyProducts = () => api.post('/admin/products/reclassify').then((r) => r.data)

export const rematchProducts = (dryRun) =>
  api.post('/admin/products/rematch', null, { params: { dryRun } }).then((r) => r.data)

export const fetchImageStatus = () => api.get('/admin/images/status').then((r) => r.data)

export const startImageSearch = (limit = 5000) =>
  api.post('/admin/images/start', null, { params: { limit } }).then((r) => r.data)

export const stopImageSearch = () => api.post('/admin/images/stop').then((r) => r.data)

import api from './client'
import { cleanParams } from './products'

export const fetchCategories = () => api.get('/categories').then((r) => r.data)

export const fetchCategory = (slug) => api.get(`/categories/${slug}`).then((r) => r.data)

export const fetchCategoryProducts = (slug, params) =>
  api.get(`/categories/${slug}/products`, { params: cleanParams(params) }).then((r) => r.data)

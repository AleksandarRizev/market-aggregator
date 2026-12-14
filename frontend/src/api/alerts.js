import api from './client'

export const fetchAlerts = () => api.get('/alerts').then((r) => r.data)

export const createAlert = (payload) => api.post('/alerts', payload).then((r) => r.data)

export const updateAlert = (id, payload) => api.put(`/alerts/${id}`, payload).then((r) => r.data)

export const deleteAlert = (id) => api.delete(`/alerts/${id}`)

export const fetchNotifications = () => api.get('/alerts/notifications').then((r) => r.data)

export const markAlertsSeen = () => api.post('/alerts/mark-seen')

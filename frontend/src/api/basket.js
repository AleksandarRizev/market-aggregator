import api from './client'

export const compareBasket = (items) =>
  api
    .post('/basket/compare', {
      items: items.map(({ productId, quantity }) => ({ productId, quantity })),
    })
    .then((r) => r.data)

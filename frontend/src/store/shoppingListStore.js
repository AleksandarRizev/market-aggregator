import { create } from 'zustand'
import { persist } from 'zustand/middleware'

export const useShoppingList = create(
  persist(
    (set, get) => ({
      items: [],

      has: (productId) => get().items.some((i) => i.productId === productId),

      add: (product, quantity = 1) =>
        set((state) => {
          const existing = state.items.find((i) => i.productId === product.id)
          if (existing) {
            return {
              items: state.items.map((i) =>
                i.productId === product.id ? { ...i, quantity: Math.min(99, i.quantity + quantity) } : i,
              ),
            }
          }
          return {
            items: [
              ...state.items,
              {
                productId: product.id,
                quantity,
                name: product.name,
                imageUrl: product.imageUrl ?? null,
                quantityLabel: product.quantity ?? null,
                categorySlug: product.category?.slug ?? null,
                minPrice: product.minPrice ?? null,
                addedAt: Date.now(),
              },
            ],
          }
        }),

      setQuantity: (productId, quantity) =>
        set((state) => ({
          items: state.items.map((i) =>
            i.productId === productId ? { ...i, quantity: Math.max(1, Math.min(99, quantity)) } : i,
          ),
        })),

      remove: (productId) => set((state) => ({ items: state.items.filter((i) => i.productId !== productId) })),

      clear: () => set({ items: [] }),
    }),
    { name: 'pazarmk-shopping-list', version: 1 },
  ),
)

export const selectListCount = (state) => state.items.reduce((sum, i) => sum + i.quantity, 0)

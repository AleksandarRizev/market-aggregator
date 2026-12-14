export const SORT_OPTIONS = [
  { value: 'popular', label: 'Најпопуларни' },
  { value: 'price_asc', label: 'Цена: најниска прво' },
  { value: 'price_desc', label: 'Цена: највисока прво' },
  { value: 'savings_desc', label: 'Најголема заштеда' },
  { value: 'discount_desc', label: 'Најголем попуст' },
  { value: 'name_asc', label: 'Име: А-Ш' },
  { value: 'newest', label: 'Најнови' },
]

export const SEARCH_SORT_OPTIONS = [{ value: 'relevance', label: 'Најрелевантни' }, ...SORT_OPTIONS]

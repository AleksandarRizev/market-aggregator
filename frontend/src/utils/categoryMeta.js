import {
  Apple,
  Baby,
  Beef,
  Coffee,
  Cookie,
  Croissant,
  CupSoda,
  Droplets,
  Fish,
  Lamp,
  LayoutGrid,
  Milk,
  PawPrint,
  Salad,
  Snowflake,
  SprayCan,
  Wheat,
  Wine,
} from 'lucide-react'

const META = {
  'ovoshje-zelenchuk': { icon: Apple, bg: '#e8f5e1', fg: '#3f7d20' },
  'mlechni-proizvodi': { icon: Milk, bg: '#e6f0fa', fg: '#2f6da8' },
  'meso-delikatesi': { icon: Beef, bg: '#fbe7e4', fg: '#b23a2e' },
  'riba-morsko': { icon: Fish, bg: '#dff3f3', fg: '#1f7a7a' },
  'leb-peciva': { icon: Croissant, bg: '#fbf0dc', fg: '#a8671a' },
  namirnici: { icon: Wheat, bg: '#fff3d4', fg: '#9a6b00' },
  'slatki-grickalki': { icon: Cookie, bg: '#fbe6f0', fg: '#b03c74' },
  pijaloci: { icon: CupSoda, bg: '#e2f3fb', fg: '#1a7fa8' },
  'kafe-chaj': { icon: Coffee, bg: '#f1e7df', fg: '#7a4b2a' },
  alkohol: { icon: Wine, bg: '#f1e6f7', fg: '#7b3f9e' },
  'zamrznata-hrana': { icon: Snowflake, bg: '#e6f1ff', fg: '#3269c4' },
  'zdrava-hrana': { icon: Salad, bg: '#edf7dc', fg: '#5b8a12' },
  bebe: { icon: Baby, bg: '#ffede3', fg: '#c15c2b' },
  'lichna-higiena': { icon: Droplets, bg: '#eee9fb', fg: '#5e4bb5' },
  'kukjna-higiena': { icon: SprayCan, bg: '#e3f2f7', fg: '#22708c' },
  milenici: { icon: PawPrint, bg: '#fcedda', fg: '#b06418' },
  'dom-drugo': { icon: Lamp, bg: '#eef0ee', fg: '#56635a' },
}

const FALLBACK = { icon: LayoutGrid, bg: '#eef8f0', fg: '#1b4332' }

export function categoryMeta(category) {
  if (!category) return FALLBACK
  if (typeof category === 'string') return META[category] ?? FALLBACK
  const rootSlug = category.parent?.slug ?? category.slug
  return META[rootSlug] ?? FALLBACK
}

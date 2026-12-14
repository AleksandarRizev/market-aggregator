import { useQuery } from '@tanstack/react-query'
import { ArrowRight, Database, FileText, GitMerge, Tags, Timer } from 'lucide-react'
import { Link } from 'react-router-dom'
import { fetchStats } from '@/api/products'
import { MarketMark } from '@/components/common/MarketBadge'
import PageHeader from '@/components/common/PageHeader'
import { useMarkets } from '@/hooks/useCatalog'
import { countLabel, formatNumber, formatRelative } from '@/utils/format'
import styles from './AboutPage.module.css'

const STEPS = [
  {
    icon: Timer,
    title: 'Ноќно преземање',
    text: 'Секоја ноќ во 02:00 системот ги презема ценовниците што маркетите се законски обврзани јавно да ги објавуваат. Помеѓу барањата има пауза од 300-500 ms, за да не се оптоварат нивните сервери.',
  },
  {
    icon: FileText,
    title: 'Читање на ценовниците',
    text: 'Веро и Рамстор објавуваат HTML табели (Jsoup), Зур ги враќа цените преку AJAX барање, а Кам објавува дневен PDF документ. PDF табелата се реконструира според позицијата на секој знак и линиите на табелата.',
  },
  {
    icon: GitMerge,
    title: 'Поврзување на производите',
    text: 'Имињата се нормализираат (кирилица/латиница, кратенки, редослед на зборови) и се споредуваат со тежинска сличност во која ретките зборови, како брендовите, вредат повеќе. Се споредуваат само производи со исто пакување, а различни вкусови и варијанти никогаш не се спојуваат. На страницата се прикажуваат само производите што се продаваат во барем два маркети.',
  },
  {
    icon: Tags,
    title: 'Автоматска категоризација',
    text: 'Правила со клучни зборови ги распоредуваат производите во 17 категории и околу 100 поткатегории. Администраторот може рачно да ги коригира.',
  },
  {
    icon: Database,
    title: 'Историја и известувања',
    text: 'Секоја промена на цената се зачувува. По секое ажурирање се проверуваат известувањата на корисниците и се активираат оние чија целна цена е постигната.',
  },
]

const STACK = [
  { label: 'Backend', items: ['Java 21', 'Spring Boot 4', 'Spring Security + JWT', 'PostgreSQL', 'Flyway'] },
  { label: 'Преземање', items: ['Jsoup', 'Apache PDFBox'] },
  { label: 'Frontend', items: ['React 19', 'Vite', 'TanStack Query', 'Zustand', 'Recharts'] },
]

function Sidebar() {
  const { data: stats } = useQuery({ queryKey: ['stats'], queryFn: fetchStats })
  const { data: markets = [] } = useMarkets()
  const figures = [
    { value: stats?.productCount, label: 'производи во 2+ маркети' },
    { value: stats?.offerCount, label: 'цени што се споредуваат' },
    { value: stats?.promotionCount, label: 'активни акции' },
    { value: stats?.allMarketsProducts, label: 'производи во сите маркети' },
  ]
  return (
    <aside className={styles.side}>
      <section className={`${styles.panel} ${styles.figures}`}>
        <h2 className={styles.panelTitle}>Во бројки</h2>
        <dl>
          {figures.map((f) => (
            <div key={f.label}>
              <dt className="tabular">{f.value === undefined ? '-' : formatNumber(f.value)}</dt>
              <dd>{f.label}</dd>
            </div>
          ))}
        </dl>
        {stats?.lastUpdated && (
          <p className={styles.updated}>
            <span className={styles.liveDot} /> Последно ажурирање {formatRelative(stats.lastUpdated)}
          </p>
        )}
      </section>

      <section className={styles.panel}>
        <h2 className={styles.panelTitle}>Маркети што се следат</h2>
        <ul className={styles.markets}>
          {markets.map((m) => (
            <li key={m.id}>
              <Link to={`/markets/${m.slug}`}>
                <MarketMark market={m} size={34} />
                <span>
                  <strong>{m.name}</strong>
                  <small>{countLabel(m.productCount, 'производ', 'производи')}</small>
                </span>
                <ArrowRight size={16} />
              </Link>
            </li>
          ))}
        </ul>
      </section>

      <section className={styles.panel}>
        <h2 className={styles.panelTitle}>Технологии</h2>
        {STACK.map((group) => (
          <div key={group.label} className={styles.stack}>
            <span>{group.label}</span>
            <ul>
              {group.items.map((item) => (
                <li key={item}>{item}</li>
              ))}
            </ul>
          </div>
        ))}
      </section>
    </aside>
  )
}

export default function AboutPage() {
  return (
    <div className="container page">
      <PageHeader
        breadcrumbs={[{ label: 'За проектот' }]}
        title="Како работи PazarMK"
        description="Дипломски проект: систем за собирање, обработка и споредба на цените во македонските маркети."
      />
      <div className={styles.layout}>
        <div>
          <ol className={styles.steps}>
            {STEPS.map((s, i) => (
              <li key={s.title} className={styles.step}>
                <span className={styles.icon}>
                  <s.icon size={22} />
                </span>
                <div>
                  <span className={styles.no}>Чекор {i + 1}</span>
                  <h2>{s.title}</h2>
                  <p>{s.text}</p>
                </div>
              </li>
            ))}
          </ol>
          <div className={styles.note}>
            <h3>Напомена</h3>
            <p>
              Цените се информативни и се преземени од јавно достапните ценовници на маркетите. Можни се разлики помеѓу
              продавниците од ист синџир и доцнење до следното ажурирање. Проектот е изработен исклучиво за едукативни цели.
            </p>
          </div>
        </div>
        <Sidebar />
      </div>
    </div>
  )
}

import { Link } from 'react-router-dom'
import Logo from '@/components/common/Logo'
import { MarketMark } from '@/components/common/MarketBadge'
import { useCategories, useMarkets } from '@/hooks/useCatalog'
import styles from './Footer.module.css'

export default function Footer() {
  const { data: markets = [] } = useMarkets()
  const { data: categories = [] } = useCategories()

  return (
    <footer className={styles.footer}>
      <div className={`container ${styles.grid}`}>
        <div className={styles.brand}>
          <Logo inverted />
          <p>
            Споредете ги цените во најголемите македонски маркети на едно место. Цените се преземаат секоја ноќ од
            јавно објавените ценовници.
          </p>
        </div>

        <div>
          <h4>Маркети</h4>
          <ul>
            {markets.map((m) => (
              <li key={m.id}>
                <Link to={`/markets/${m.slug}`} className={styles.market}>
                  <MarketMark market={m} size={20} /> {m.name}
                </Link>
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h4>Категории</h4>
          <ul className={styles.twoCol}>
            {categories.slice(0, 10).map((c) => (
              <li key={c.id}>
                <Link to={`/categories/${c.slug}`}>{c.name}</Link>
              </li>
            ))}
          </ul>
        </div>

        <div>
          <h4>PazarMK</h4>
          <ul>
            <li>
              <Link to="/akcii">Актуелни акции</Link>
            </li>
            <li>
              <Link to="/lista">Листа за пазарење</Link>
            </li>
            <li>
              <Link to="/dashboard">Мој профил</Link>
            </li>
            <li>
              <Link to="/za-nas">За проектот</Link>
            </li>
          </ul>
        </div>
      </div>
      <div className={`container ${styles.bottom}`}>
        <span>© {new Date().getFullYear()} PazarMK · Дипломски труд</span>
        <span>
          Цените се информативни. Проверете ја цената во продавницата пред купување.
        </span>
      </div>
    </footer>
  )
}

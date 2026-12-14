import { Bell, Heart, ShoppingBasket } from 'lucide-react'
import EmbroideryPattern from '@/components/common/EmbroideryPattern'
import Logo from '@/components/common/Logo'
import styles from './AuthLayout.module.css'

const BENEFITS = [
  { icon: Heart, title: 'Омилени производи', text: 'Зачувајте ги производите што ги купувате најчесто.' },
  { icon: Bell, title: 'Известувања за цени', text: 'Дознајте штом цената падне под вашиот лимит.' },
  { icon: ShoppingBasket, title: 'Паметно пазарење', text: 'Споредете ја целата кошничка низ маркетите.' },
]

export default function AuthLayout({ title, subtitle, children }) {
  return (
    <div className={styles.page}>
      <div className={`container ${styles.grid}`}>
        <aside className={styles.brand}>
          <EmbroideryPattern className={styles.pattern} opacity={0.09} />
          <div className={styles.brandInner}>
            <Logo inverted />
            <h2>Пазарете попаметно, секој ден.</h2>
            <ul>
              {BENEFITS.map((b) => (
                <li key={b.title}>
                  <span>
                    <b.icon size={18} />
                  </span>
                  <div>
                    <strong>{b.title}</strong>
                    <p>{b.text}</p>
                  </div>
                </li>
              ))}
            </ul>
          </div>
        </aside>
        <section className={styles.formSide}>
          <div className={styles.formInner}>
            <h1>{title}</h1>
            {subtitle && <p className={styles.subtitle}>{subtitle}</p>}
            {children}
          </div>
        </section>
      </div>
    </div>
  )
}

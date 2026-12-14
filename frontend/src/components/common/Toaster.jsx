import { CircleAlert, CircleCheck, Info, X } from 'lucide-react'
import { useToastStore } from '@/store/toastStore'
import styles from './Toaster.module.css'

const ICONS = { success: CircleCheck, error: CircleAlert, info: Info }

export default function Toaster() {
  const toasts = useToastStore((s) => s.toasts)
  const dismiss = useToastStore((s) => s.dismiss)

  return (
    <div className={styles.region} aria-live="polite">
      {toasts.map((t) => {
        const Icon = ICONS[t.tone] ?? Info
        return (
          <div key={t.id} className={`${styles.toast} ${styles[t.tone]}`}>
            <Icon size={20} className={styles.icon} />
            <div className={styles.text}>
              <strong>{t.title}</strong>
              {t.description && <span>{t.description}</span>}
            </div>
            <button type="button" className={styles.close} onClick={() => dismiss(t.id)} aria-label="Затвори">
              <X size={16} />
            </button>
          </div>
        )
      })}
    </div>
  )
}

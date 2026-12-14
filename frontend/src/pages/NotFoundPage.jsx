import { Link } from 'react-router-dom'
import { SearchX } from 'lucide-react'
import { EmptyState } from '@/components/common/Feedback'

export default function NotFoundPage() {
  return (
    <div className="container page">
      <EmptyState
        icon={SearchX}
        title="Страницата не постои"
        description="Линкот можеби е погрешен или страницата е преместена."
        action={
          <Link to="/" className="btn btn-primary">
            Назад на почетна
          </Link>
        }
      />
    </div>
  )
}

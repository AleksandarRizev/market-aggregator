import { Eye, EyeOff, LogIn } from 'lucide-react'
import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { errorMessage } from '@/api/client'
import AuthLayout from '@/components/layout/AuthLayout'
import { useAuth } from '@/hooks/useAuth'
import { toast } from '@/store/toastStore'
import styles from './AuthPages.module.css'

export default function LoginPage() {
  const { login, isAuthenticated } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ email: '', password: '' })
  const [showPassword, setShowPassword] = useState(false)
  const from = location.state?.from ?? '/'

  if (isAuthenticated && !login.isSuccess) return <Navigate to={from} replace />

  const submit = (e) => {
    e.preventDefault()
    login.mutate(form, {
      onSuccess: (data) => {
        toast.success(`Добредојдовте, ${data.user.firstName}`)
        navigate(from, { replace: true })
      },
    })
  }

  return (
    <AuthLayout title="Најава" subtitle="Најавете се за омилени производи и известувања за цени.">
      <form className={styles.form} onSubmit={submit} noValidate>
        {login.isError && <div className={styles.alert}>{errorMessage(login.error)}</div>}
        <label className="field">
          <span className="field-label">Е-пошта</span>
          <input
            className="input"
            type="email"
            autoComplete="email"
            value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })}
            required
            autoFocus
          />
        </label>
        <label className="field">
          <span className="field-label">Лозинка</span>
          <div className={styles.passwordWrap}>
            <input
              className="input"
              type={showPassword ? 'text' : 'password'}
              autoComplete="current-password"
              value={form.password}
              onChange={(e) => setForm({ ...form, password: e.target.value })}
              required
            />
            <button
              type="button"
              className={styles.eye}
              onClick={() => setShowPassword((s) => !s)}
              aria-label={showPassword ? 'Сокриј лозинка' : 'Прикажи лозинка'}
            >
              {showPassword ? <EyeOff size={18} /> : <Eye size={18} />}
            </button>
          </div>
        </label>
        <button type="submit" className="btn btn-primary btn-lg btn-block" disabled={login.isPending || !form.email || !form.password}>
          <LogIn size={18} /> {login.isPending ? 'Се најавувате...' : 'Најави се'}
        </button>
        <p className={styles.switch}>
          Немате профил? <Link to="/register" state={location.state}>Регистрирајте се</Link>
        </p>
      </form>
    </AuthLayout>
  )
}

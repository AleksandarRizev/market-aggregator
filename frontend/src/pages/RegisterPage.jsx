import { Check, UserPlus } from 'lucide-react'
import { useState } from 'react'
import { Link, Navigate, useLocation, useNavigate } from 'react-router-dom'
import { errorMessage } from '@/api/client'
import AuthLayout from '@/components/layout/AuthLayout'
import { useAuth } from '@/hooks/useAuth'
import { toast } from '@/store/toastStore'
import styles from './AuthPages.module.css'

const RULES = [
  { test: (p) => p.length >= 8, label: 'Најмалку 8 знаци' },
  { test: (p) => /\p{L}/u.test(p), label: 'Барем една буква' },
  { test: (p) => /\d/.test(p), label: 'Барем една бројка' },
]

export default function RegisterPage() {
  const { register, isAuthenticated } = useAuth()
  const navigate = useNavigate()
  const location = useLocation()
  const [form, setForm] = useState({ firstName: '', lastName: '', email: '', password: '' })
  const [touched, setTouched] = useState(false)
  const from = location.state?.from ?? '/'

  if (isAuthenticated && !register.isSuccess) return <Navigate to={from} replace />

  const fieldErrors = register.error?.response?.data?.fieldErrors ?? {}
  const passwordOk = RULES.every((r) => r.test(form.password))
  const emailOk = /^\S+@\S+\.\S+$/.test(form.email)
  const valid = form.firstName.trim() && form.lastName.trim() && emailOk && passwordOk

  const submit = (e) => {
    e.preventDefault()
    setTouched(true)
    if (!valid) return
    register.mutate(form, {
      onSuccess: (data) => {
        toast.success('Профилот е креиран', `Добредојдовте, ${data.user.firstName}!`)
        navigate(from, { replace: true })
      },
    })
  }

  const set = (key) => (e) => setForm({ ...form, [key]: e.target.value })

  return (
    <AuthLayout title="Креирајте профил" subtitle="Бесплатно е и трае помалку од минута.">
      <form className={styles.form} onSubmit={submit} noValidate>
        {register.isError && <div className={styles.alert}>{errorMessage(register.error)}</div>}
        <div className={styles.row}>
          <label className="field">
            <span className="field-label">Име</span>
            <input
              className={`input ${touched && !form.firstName.trim() ? 'has-error' : ''}`}
              autoComplete="given-name"
              value={form.firstName}
              onChange={set('firstName')}
              autoFocus
            />
            {fieldErrors.firstName && <span className="field-error">{fieldErrors.firstName}</span>}
          </label>
          <label className="field">
            <span className="field-label">Презиме</span>
            <input
              className={`input ${touched && !form.lastName.trim() ? 'has-error' : ''}`}
              autoComplete="family-name"
              value={form.lastName}
              onChange={set('lastName')}
            />
            {fieldErrors.lastName && <span className="field-error">{fieldErrors.lastName}</span>}
          </label>
        </div>
        <label className="field">
          <span className="field-label">Е-пошта</span>
          <input
            className={`input ${touched && !emailOk ? 'has-error' : ''}`}
            type="email"
            autoComplete="email"
            value={form.email}
            onChange={set('email')}
          />
          {touched && !emailOk && <span className="field-error">Внесете валидна е-пошта</span>}
          {fieldErrors.email && <span className="field-error">{fieldErrors.email}</span>}
        </label>
        <label className="field">
          <span className="field-label">Лозинка</span>
          <input
            className={`input ${touched && !passwordOk ? 'has-error' : ''}`}
            type="password"
            autoComplete="new-password"
            value={form.password}
            onChange={set('password')}
          />
        </label>
        <ul className={styles.rules}>
          {RULES.map((r) => {
            const ok = r.test(form.password)
            return (
              <li key={r.label} className={ok ? styles.ruleOk : undefined}>
                <Check size={14} /> {r.label}
              </li>
            )
          })}
        </ul>
        <button type="submit" className="btn btn-primary btn-lg btn-block" disabled={register.isPending}>
          <UserPlus size={18} /> {register.isPending ? 'Се креира...' : 'Креирај профил'}
        </button>
        <p className={styles.switch}>
          Веќе имате профил? <Link to="/login" state={location.state}>Најавете се</Link>
        </p>
      </form>
    </AuthLayout>
  )
}

import { useQuery } from '@tanstack/react-query'
import {
  Bell,
  ChevronDown,
  ChevronRight,
  Heart,
  LayoutGrid,
  LogOut,
  Menu,
  Shield,
  ShoppingBasket,
  Store,
  Tag,
  User,
  X,
} from 'lucide-react'
import { useEffect, useRef, useState } from 'react'
import { createPortal } from 'react-dom'
import { Link, NavLink, useLocation } from 'react-router-dom'
import { fetchNotifications } from '@/api/alerts'
import Logo from '@/components/common/Logo'
import { useAuth } from '@/hooks/useAuth'
import { useCategories } from '@/hooks/useCatalog'
import { selectListCount, useShoppingList } from '@/store/shoppingListStore'
import { categoryMeta } from '@/utils/categoryMeta'
import { formatNumber } from '@/utils/format'
import SearchBar from './SearchBar'
import styles from './Navbar.module.css'

function CategoryMenu({ onClose }) {
  const { data: categories = [] } = useCategories()
  const [activeSlug, setActiveSlug] = useState(null)
  const active = categories.find((c) => c.slug === activeSlug) ?? categories[0]

  return (
    <div className={styles.megaDrop}>
      <div className={styles.mega}>
        <ul className={styles.megaList}>
          {categories.map((c) => {
            const meta = categoryMeta(c.slug)
            const Icon = meta.icon
            return (
              <li key={c.id}>
                <Link
                  to={`/categories/${c.slug}`}
                  className={`${styles.megaItem} ${active?.slug === c.slug ? styles.megaActive : ''}`}
                  onMouseEnter={() => setActiveSlug(c.slug)}
                  onFocus={() => setActiveSlug(c.slug)}
                  onClick={onClose}
                >
                  <span className={styles.megaIcon} style={{ background: meta.bg, color: meta.fg }}>
                    <Icon size={15} />
                  </span>
                  <span className={styles.megaName}>{c.name}</span>
                  <ChevronRight size={15} className={styles.megaChevron} />
                </Link>
              </li>
            )
          })}
        </ul>
        {active && (
          <div className={styles.megaPanel}>
            <div className={styles.megaHead}>
              <h3>{active.name}</h3>
              <Link to={`/categories/${active.slug}`} onClick={onClose} className={styles.megaAll}>
                Сите {formatNumber(active.productCount)} производи <ChevronRight size={15} />
              </Link>
            </div>
            <div className={styles.megaSubs}>
              {active.children.map((sub) => (
                <Link key={sub.id} to={`/categories/${sub.slug}`} onClick={onClose} className={styles.megaSub}>
                  <span>{sub.name}</span>
                  <span className={styles.megaCount}>{formatNumber(sub.productCount)}</span>
                </Link>
              ))}
            </div>
          </div>
        )}
      </div>
    </div>
  )
}

function UserMenu() {
  const { user, isAdmin, logout } = useAuth()
  const [open, setOpen] = useState(false)
  const ref = useRef(null)

  useEffect(() => {
    const onClick = (e) => !ref.current?.contains(e.target) && setOpen(false)
    document.addEventListener('mousedown', onClick)
    return () => document.removeEventListener('mousedown', onClick)
  }, [])

  const initials = `${user?.firstName?.[0] ?? ''}${user?.lastName?.[0] ?? ''}`.toUpperCase()

  return (
    <div className={styles.userMenu} ref={ref}>
      <button type="button" className={styles.avatarBtn} onClick={() => setOpen((o) => !o)} aria-expanded={open}>
        <span className={styles.avatar}>{initials || <User size={16} />}</span>
        <ChevronDown size={15} className={styles.hideSm} />
      </button>
      {open && (
        <div className={styles.dropdown} onClick={() => setOpen(false)}>
          <div className={styles.dropdownHead}>
            <strong>
              {user?.firstName} {user?.lastName}
            </strong>
            <span>{user?.email}</span>
          </div>
          <Link to="/dashboard" className={styles.dropdownItem}>
            <Heart size={16} /> Омилени
          </Link>
          <Link to="/dashboard?tab=alerts" className={styles.dropdownItem}>
            <Bell size={16} /> Известувања за цени
          </Link>
          {isAdmin && (
            <Link to="/admin" className={styles.dropdownItem}>
              <Shield size={16} /> Администрација
            </Link>
          )}
          <button type="button" className={styles.dropdownItem} onClick={logout}>
            <LogOut size={16} /> Одјава
          </button>
        </div>
      )}
    </div>
  )
}

function NotificationBell() {
  const { data } = useQuery({
    queryKey: ['me', 'notifications'],
    queryFn: fetchNotifications,
    refetchInterval: 5 * 60_000,
  })
  const count = data?.unseenTriggeredAlerts ?? 0
  return (
    <Link
      to="/dashboard?tab=alerts"
      className={`btn btn-ghost btn-icon ${styles.iconBtn}`}
      aria-label={`Известувања${count ? `: ${count} нови` : ''}`}
    >
      <Bell size={20} />
      {count > 0 && <span className={styles.count}>{count}</span>}
    </Link>
  )
}

export default function Navbar() {
  const { isAuthenticated, status } = useAuth()
  const listCount = useShoppingList(selectListCount)
  const [megaOpen, setMegaOpen] = useState(false)
  const [mobileOpen, setMobileOpen] = useState(false)
  const megaCloseTimer = useRef(null)

  const openMega = () => {
    clearTimeout(megaCloseTimer.current)
    setMegaOpen(true)
  }
  const closeMegaSoon = () => {
    clearTimeout(megaCloseTimer.current)
    megaCloseTimer.current = setTimeout(() => setMegaOpen(false), 250)
  }
  const closeMega = () => {
    clearTimeout(megaCloseTimer.current)
    setMegaOpen(false)
  }
  useEffect(() => () => clearTimeout(megaCloseTimer.current), [])
  const location = useLocation()
  const { data: categories = [] } = useCategories()

  const routeKey = location.pathname + location.search
  const [previousRoute, setPreviousRoute] = useState(routeKey)
  if (previousRoute !== routeKey) {
    setPreviousRoute(routeKey)
    setMegaOpen(false)
    setMobileOpen(false)
  }

  useEffect(() => {
    document.body.style.overflow = mobileOpen ? 'hidden' : ''
  }, [mobileOpen])

  return (
    <header className={styles.header}>
      <div className={`container ${styles.bar}`}>
        <button
          type="button"
          className={`btn btn-ghost btn-icon ${styles.burger}`}
          onClick={() => setMobileOpen(true)}
          aria-label="Отвори мени"
        >
          <Menu size={22} />
        </button>

        <Logo />

        <nav className={styles.nav} aria-label="Главна навигација">
          <div className={styles.megaWrap} onMouseEnter={openMega} onMouseLeave={closeMegaSoon}>
            <button
              type="button"
              className={`${styles.navLink} ${megaOpen ? styles.navActive : ''}`}
              onClick={() => setMegaOpen((o) => !o)}
              aria-expanded={megaOpen}
            >
              <LayoutGrid size={17} /> Категории <ChevronDown size={15} />
            </button>
            {megaOpen && <CategoryMenu onClose={closeMega} />}
          </div>
          <NavLink to="/akcii" className={({ isActive }) => `${styles.navLink} ${isActive ? styles.navActive : ''}`}>
            <Tag size={17} /> Акции
          </NavLink>
          <NavLink to="/markets" className={({ isActive }) => `${styles.navLink} ${isActive ? styles.navActive : ''}`}>
            <Store size={17} /> Маркети
          </NavLink>
        </nav>

        <div className={styles.search}>
          <SearchBar />
        </div>

        <div className={styles.actions}>
          {isAuthenticated && <NotificationBell />}
          <Link to="/lista" className={`btn btn-ghost btn-icon ${styles.iconBtn}`} aria-label="Листа за пазарење">
            <ShoppingBasket size={21} />
            {listCount > 0 && <span className={`${styles.count} ${styles.countAccent}`}>{listCount}</span>}
          </Link>
          {isAuthenticated ? (
            <UserMenu />
          ) : (
            status !== 'unknown' && (
              <div className={styles.authLinks}>
                <Link to="/login" className="btn btn-ghost btn-sm">
                  Најава
                </Link>
                <Link to="/register" className={`btn btn-primary btn-sm ${styles.hideSm}`}>
                  Регистрација
                </Link>
              </div>
            )
          )}
        </div>
      </div>

      <div className={`container ${styles.mobileSearch}`}>
        <SearchBar placeholder="Пребарајте производи..." />
      </div>

      {mobileOpen && createPortal(
        <div className={styles.drawerBackdrop} onClick={() => setMobileOpen(false)}>
          <aside className={styles.drawer} onClick={(e) => e.stopPropagation()} aria-label="Мени">
            <div className={styles.drawerHead}>
              <Logo />
              <button type="button" className="btn btn-ghost btn-icon" onClick={() => setMobileOpen(false)} aria-label="Затвори мени">
                <X size={22} />
              </button>
            </div>
            <nav className={styles.drawerNav}>
              <Link to="/akcii" className={styles.drawerLink}>
                <Tag size={18} /> Акции
              </Link>
              <Link to="/markets" className={styles.drawerLink}>
                <Store size={18} /> Маркети
              </Link>
              <Link to="/lista" className={styles.drawerLink}>
                <ShoppingBasket size={18} /> Листа за пазарење {listCount > 0 && <span className="badge badge-green">{listCount}</span>}
              </Link>
              {isAuthenticated && (
                <Link to="/dashboard" className={styles.drawerLink}>
                  <Heart size={18} /> Мој профил
                </Link>
              )}
            </nav>
            <p className={styles.drawerLabel}>Категории</p>
            <nav className={styles.drawerCats}>
              {categories.map((c) => {
                const meta = categoryMeta(c.slug)
                const Icon = meta.icon
                return (
                  <Link key={c.id} to={`/categories/${c.slug}`} className={styles.drawerCat}>
                    <span className={styles.megaIcon} style={{ background: meta.bg, color: meta.fg }}>
                      <Icon size={16} />
                    </span>
                    {c.name}
                  </Link>
                )
              })}
            </nav>
            {!isAuthenticated && (
              <div className={styles.drawerAuth}>
                <Link to="/login" className="btn btn-outline btn-block">
                  Најава
                </Link>
                <Link to="/register" className="btn btn-primary btn-block">
                  Регистрација
                </Link>
              </div>
            )}
          </aside>
        </div>,
        document.body,
      )}
    </header>
  )
}

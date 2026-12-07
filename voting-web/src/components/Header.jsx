import { Link, NavLink, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';

export default function Header() {
  const { session, isAdmin, logout } = useAuth();
  const navigate = useNavigate();

  return (
    <header className="header">
      <div className="flag" aria-hidden="true" />
      <div className="header-inner">
        <Link to="/" className="brand">
          <svg width="30" height="30" viewBox="0 0 32 32" aria-hidden="true">
            <rect width="32" height="32" rx="4" fill="var(--ink)" />
            <path d="M8 17l5 5 11-12" stroke="var(--sun)" strokeWidth="4" fill="none" />
          </svg>
          <span>Votaciones</span>
        </Link>

        <nav className="nav" aria-label="Principal">
          <NavLink to="/" end>Resultados</NavLink>
          <NavLink to="/votar">Votar</NavLink>
          {isAdmin && <NavLink to="/admin">Administración</NavLink>}
        </nav>

        <div className="session">
          {session ? (
            <>
              <span className="who" title={session.email}>
                {session.email}
                <small>{isAdmin ? 'Administrador' : 'Votante'}</small>
              </span>
              <button
                className="btn ghost"
                onClick={() => {
                  logout();
                  navigate('/');
                }}
              >
                Cerrar sesión
              </button>
            </>
          ) : (
            <>
              <Link className="btn ghost" to="/login">Iniciar sesión</Link>
              <Link className="btn" to="/registro">Registrarme</Link>
            </>
          )}
        </div>
      </div>
    </header>
  );
}

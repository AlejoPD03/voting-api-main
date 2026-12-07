import { useState } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useAuth } from '../auth.jsx';
import { ErrorNote } from '../components/ui.jsx';

export default function Login() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [form, setForm] = useState({ email: '', password: '' });
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const set = (k) => (e) => setForm({ ...form, [k]: e.target.value });

  const submit = async (e) => {
    e.preventDefault();
    setBusy(true);
    setError(null);
    try {
      const s = await login(form);
      navigate(s.role === 'ADMIN' ? '/admin' : '/votar');
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div className="auth card">
      <h1>Iniciar sesión</h1>
      <form onSubmit={submit} className="form">
        <label>
          Correo electrónico
          <input type="email" required autoComplete="email" value={form.email} onChange={set('email')} />
        </label>
        <label>
          Contraseña
          <input type="password" required autoComplete="current-password" value={form.password} onChange={set('password')} />
        </label>
        <ErrorNote error={error} />
        <button className="btn big" disabled={busy}>{busy ? 'Entrando…' : 'Entrar'}</button>
      </form>
      <p className="muted">
        ¿Aún no tienes cuenta? <Link to="/registro">Regístrate como votante</Link>
      </p>
    </div>
  );
}

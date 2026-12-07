import { useCallback, useEffect, useRef, useState } from 'react';

// Carga datos async. `loading` solo es true en la primera carga,
// así el refresco automático no hace parpadear la pantalla.
export function useAsync(fn, deps = []) {
  const [state, setState] = useState({ data: null, error: null, loading: true });
  const fnRef = useRef(fn);
  fnRef.current = fn;

  const reload = useCallback(async () => {
    try {
      const data = await fnRef.current();
      setState({ data, error: null, loading: false });
    } catch (error) {
      setState((s) => ({ data: s.data, error, loading: false }));
    }
  }, []);

  useEffect(() => {
    reload();
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, deps);

  return { ...state, reload };
}

// Color estable por sigla de partido (mismo partido, mismo color en toda la app).
export function partyColor(acronym = '') {
  let h = 0;
  for (const ch of acronym) h = (h * 31 + ch.charCodeAt(0)) % 360;
  return `hsl(${h} 62% 38%)`;
}

export const fmtDate = (iso) =>
  iso
    ? new Date(iso).toLocaleString('es-CO', { dateStyle: 'medium', timeStyle: 'short' })
    : '—';

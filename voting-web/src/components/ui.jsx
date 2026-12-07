import { useEffect, useState } from "react";

/**
 * Convierte fechas LocalDateTime de Spring Boot (ej. "2026-12-06T18:45:00")
 * a milisegundos en hora local de forma consistente en todos los navegadores.
 */
export function parseLocalDateTime(value) {
  if (!value) return null;
  if (value instanceof Date) return value.getTime();

  const text = String(value).trim();
  const match = text.match(
    /^(\d{4})-(\d{2})-(\d{2})[T ](\d{2}):(\d{2})(?::(\d{2}))?/,
  );
  if (match) {
    const [, y, m, d, hh, mm, ss = "0"] = match;
    return new Date(
      Number(y),
      Number(m) - 1,
      Number(d),
      Number(hh),
      Number(mm),
      Number(ss),
    ).getTime();
  }

  const parsed = Date.parse(text);
  return Number.isNaN(parsed) ? null : parsed;
}

/**
 * Calcula la fase real de una eleccion en el instante indicado (nowMs):
 * - PREPARATION: antes de startDate (solo aqui se gestionan candidatos)
 * - VOTING: entre startDate y endDate (se admiten votos)
 * - CLOSED: desde endDate en adelante (resultados finales, borrado logico permitido)
 */
export function getElectionPhase(election, nowMs = Date.now()) {
  if (!election) return "CLOSED";

  const startMs = parseLocalDateTime(election.startDate);
  const endMs = parseLocalDateTime(election.endDate);

  if (startMs !== null && endMs !== null) {
    if (nowMs < startMs) return "PREPARATION";
    if (nowMs < endMs) return "VOTING";
    return "CLOSED";
  }

  const raw = String(election.status || "").toUpperCase();
  if (raw === "PREPARATION") return "PREPARATION";
  if (raw === "VOTING" || raw === "ACTIVE") return "VOTING";
  return "CLOSED";
}

/**
 * Formatea una duracion en milisegundos como cuenta regresiva legible (ej. "1d 02:15:09" o "01:42").
 */
export function formatCountdown(ms) {
  const totalSeconds = Math.max(0, Math.ceil(ms / 1000));
  const days = Math.floor(totalSeconds / 86400);
  const hours = Math.floor((totalSeconds % 86400) / 3600);
  const minutes = Math.floor((totalSeconds % 3600) / 60);
  const seconds = totalSeconds % 60;
  const pad = (n) => String(n).padStart(2, "0");

  if (days > 0) return `${days}d ${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  if (hours > 0) return `${pad(hours)}:${pad(minutes)}:${pad(seconds)}`;
  return `${pad(minutes)}:${pad(seconds)}`;
}

/**
 * Hook que actualiza la hora actual cada segundo para refrescar fases y temporizadores
 * automaticamente sin necesidad de recargar la pagina.
 */
export function useClock(intervalMs = 1000) {
  const [nowMs, setNowMs] = useState(() => Date.now());

  useEffect(() => {
    const id = setInterval(() => setNowMs(Date.now()), intervalMs);
    return () => clearInterval(id);
  }, [intervalMs]);

  return nowMs;
}

export function ErrorNote({ error, onRetry }) {
  if (!error) return null;
  return (
    <div className="note error" role="alert">
      <span>{error.message || String(error)}</span>
      {onRetry && (
        <button className="btn small ghost" onClick={onRetry}>
          Reintentar
        </button>
      )}
    </div>
  );
}

export function Loading({ label = "Cargando…" }) {
  return (
    <div className="loading" role="status">
      <span className="spinner" aria-hidden="true" />
      {label}
    </div>
  );
}

export function Empty({ title, children }) {
  return (
    <div className="empty">
      <strong>{title}</strong>
      <p>{children}</p>
    </div>
  );
}

/**
 * Etiqueta visual para las 3 fases oficiales de una eleccion.
 */
export function StatusChip({ status, election, nowMs }) {
  const phase = election
    ? getElectionPhase(election, nowMs)
    : (() => {
        const raw = String(status || "").toUpperCase();
        if (raw === "PREPARATION") return "PREPARATION";
        if (raw === "VOTING" || raw === "ACTIVE") return "VOTING";
        return "CLOSED";
      })();

  if (phase === "PREPARATION") {
    return (
      <span
        className="chip"
        style={{
          background: "rgba(245, 158, 11, 0.16)",
          color: "#d97706",
          border: "1px solid rgba(245, 158, 11, 0.45)",
        }}
      >
        Preparación
      </span>
    );
  }

  if (phase === "VOTING") {
    return <span className="chip on">En votación</span>;
  }

  return <span className="chip off">Cerrada</span>;
}

/**
 * Muestra la cuenta regresiva en vivo para la siguiente transicion de fase.
 */
export function PhaseCountdown({ election, nowMs }) {
  const phase = getElectionPhase(election, nowMs);
  const startMs = parseLocalDateTime(election?.startDate);
  const endMs = parseLocalDateTime(election?.endDate);

  if (phase === "PREPARATION" && startMs !== null) {
    return (
      <span
        className="muted"
        style={{ fontSize: "0.85em", display: "inline-block" }}
      >
        Votación inicia en <strong>{formatCountdown(startMs - nowMs)}</strong>
      </span>
    );
  }

  if (phase === "VOTING" && endMs !== null) {
    return (
      <span
        className="muted"
        style={{ fontSize: "0.85em", display: "inline-block" }}
      >
        Cierra en <strong>{formatCountdown(endMs - nowMs)}</strong>
      </span>
    );
  }

  return (
    <span
      className="muted"
      style={{ fontSize: "0.85em", display: "inline-block" }}
    >
      Finalizada
    </span>
  );
}

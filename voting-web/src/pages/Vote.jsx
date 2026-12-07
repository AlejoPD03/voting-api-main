import { useEffect, useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { api } from "../api.js";
import { useAuth } from "../auth.jsx";
import { partyColor, useAsync } from "../hooks.js";
import {
  Empty,
  ErrorNote,
  Loading,
  PhaseCountdown,
  StatusChip,
  getElectionPhase,
  useClock,
} from "../components/ui.jsx";

const votedKey = (voterId) => `votaciones.voted.${voterId}`;
const readVoted = (voterId) => {
  try {
    return JSON.parse(localStorage.getItem(votedKey(voterId))) || [];
  } catch {
    return [];
  }
};

export default function Vote() {
  const {
    session,
    isAdmin,
    isVoter,
    approvalStatus,
    rejectionReason,
    refreshSession,
  } = useAuth();
  const [checking, setChecking] = useState(false);

  // Mientras la cuenta esta pendiente, consulta cada 10 s por si el admin ya la aprobo
  useEffect(() => {
    if (!session || !isVoter || approvalStatus !== "PENDING") return;
    const id = setInterval(() => {
      refreshSession();
    }, 10000);
    return () => clearInterval(id);
  }, [session, isVoter, approvalStatus, refreshSession]);

  const handleManualCheck = async () => {
    setChecking(true);
    try {
      await refreshSession();
    } finally {
      setChecking(false);
    }
  };

  if (!session) {
    return (
      <Empty title="Inicia sesión para votar">
        Necesitas una cuenta de votante. <Link to="/login">Inicia sesión</Link>{" "}
        o <Link to="/registro">regístrate</Link>.
      </Empty>
    );
  }
  if (isAdmin || !isVoter) {
    return (
      <Empty title="Las cuentas de administrador no votan">
        Entra con una cuenta de votante para emitir un voto. Puedes ver el
        conteo en <Link to="/">Resultados</Link>.
      </Empty>
    );
  }

  if (approvalStatus === "PENDING") {
    return (
      <div
        className="card"
        style={{ maxWidth: "580px", margin: "0 auto", textAlign: "center" }}
      >
        <span
          className="chip"
          style={{
            background: "rgba(245, 158, 11, 0.16)",
            color: "#b45309",
            border: "1px solid rgba(245, 158, 11, 0.45)",
          }}
        >
          Verificación pendiente
        </span>
        <h1 style={{ marginTop: "12px" }}>Tu cuenta está en revisión</h1>
        <p className="muted">
          Recibimos tu número de cédula y tu foto correctamente. Un
          administrador debe aprobar tu identidad antes de habilitar tu tarjetón
          de votación.
        </p>
        <div
          className="row"
          style={{ justifyContent: "center", marginTop: "18px", gap: "10px" }}
        >
          <button
            type="button"
            className="btn"
            onClick={handleManualCheck}
            disabled={checking}
          >
            {checking ? "Verificando…" : "Comprobar estado ahora"}
          </button>
          <Link className="btn ghost" to="/">
            Ver resultados
          </Link>
        </div>
      </div>
    );
  }

  if (approvalStatus === "REJECTED") {
    return (
      <div
        className="card"
        style={{ maxWidth: "580px", margin: "0 auto", textAlign: "center" }}
      >
        <span className="chip off">Registro rechazado</span>
        <h1 style={{ marginTop: "12px" }}>Tu solicitud no fue aprobada</h1>
        <p className="muted">
          Un administrador revisó tu solicitud y no habilitó tu cuenta para
          votar.
        </p>
        {rejectionReason && (
          <div
            className="note error"
            role="alert"
            style={{ textAlign: "left", margin: "16px 0" }}
          >
            <span>
              <strong>Motivo:</strong> {rejectionReason}
            </span>
          </div>
        )}
        <div
          className="row"
          style={{ justifyContent: "center", marginTop: "16px", gap: "10px" }}
        >
          <button
            type="button"
            className="btn ghost"
            onClick={handleManualCheck}
            disabled={checking}
          >
            {checking ? "Actualizando…" : "Volver a consultar estado"}
          </button>
          <Link className="btn" to="/">
            Ir a Resultados
          </Link>
        </div>
      </div>
    );
  }

  return <Ballot session={session} />;
}

function Ballot({ session }) {
  const nowMs = useClock(1000);

  const { data, error, loading, reload } = useAsync(async () => {
    const [elections, candidates, parties] = await Promise.all([
      api.elections.list(),
      api.candidates.list(),
      api.parties.list(),
    ]);
    return { elections, candidates, parties };
  }, []);

  const [electionId, setElectionId] = useState(null);
  const [choice, setChoice] = useState(null);
  const [confirming, setConfirming] = useState(false);
  const [sending, setSending] = useState(false);
  const [voteError, setVoteError] = useState(null);
  const [voted, setVoted] = useState(() => readVoted(session.voterId));
  const [justVoted, setJustVoted] = useState(false);

  // Elecciones actualmente en fase de VOTACION segun el reloj en vivo
  const openElections = useMemo(
    () =>
      (data?.elections ?? []).filter(
        (e) => getElectionPhase(e, nowMs) === "VOTING",
      ),
    [data, nowMs],
  );

  // Elecciones que aun estan en PREPARACION (proximas a abrirse)
  const prepElections = useMemo(
    () =>
      (data?.elections ?? []).filter(
        (e) => getElectionPhase(e, nowMs) === "PREPARATION",
      ),
    [data, nowMs],
  );

  // Selecciona automaticamente la primera eleccion en votacion y cierra el modal si el tiempo vence
  useEffect(() => {
    if (!openElections.length) {
      setConfirming(false);
      return;
    }
    const stillOpen = openElections.some((e) => e.id === electionId);
    if (!stillOpen) {
      setElectionId(openElections[0].id);
      setChoice(null);
      setConfirming(false);
      setJustVoted(false);
      setVoteError(null);
    }
  }, [openElections, electionId]);

  if (loading) return <Loading label="Preparando tu tarjetón…" />;
  if (!data) return <ErrorNote error={error} onRetry={reload} />;

  const partyById = Object.fromEntries(data.parties.map((p) => [p.id, p]));
  const election = openElections.find((e) => e.id === electionId);
  const candidates = data.candidates.filter((c) => c.electionId === electionId);
  const chosen = candidates.find((c) => c.id === choice);
  const alreadyVoted = voted.includes(electionId);

  const markVoted = (id) => {
    const next = [...new Set([...voted, id])];
    setVoted(next);
    localStorage.setItem(votedKey(session.voterId), JSON.stringify(next));
  };

  const submit = async () => {
    // Doble verificacion justo antes de enviar por si el reloj vencio en el ultimo segundo
    if (!election || getElectionPhase(election, Date.now()) !== "VOTING") {
      setConfirming(false);
      setVoteError(
        new Error(
          "El tiempo de votación terminó. Esta elección ya está cerrada.",
        ),
      );
      return;
    }

    setSending(true);
    setVoteError(null);
    try {
      await api.votes.cast({ candidateId: choice, electionId });
      markVoted(electionId);
      setJustVoted(true);
      setConfirming(false);
    } catch (e) {
      if (e.status === 409 && /ya ha emitido/i.test(e.message))
        markVoted(electionId);
      setVoteError(e);
      setConfirming(false);
    } finally {
      setSending(false);
    }
  };

  const pickElection = (id) => {
    setElectionId(id);
    setChoice(null);
    setJustVoted(false);
    setVoteError(null);
  };

  if (openElections.length === 0) {
    return (
      <div className="stack">
        <Empty title="No hay elecciones en fase de votación">
          {prepElections.length > 0
            ? "Hay elecciones en preparación. Apenas termine el contador se abrirá tu tarjetón automáticamente."
            : "Cuando se abra una elección, aparecerá aquí tu tarjetón. Puedes consultar las elecciones cerradas en "}
          {prepElections.length === 0 && <Link to="/">Resultados</Link>}
          {prepElections.length === 0 && "."}
        </Empty>

        {prepElections.map((e) => (
          <article className="card" key={e.id}>
            <div className="card-head">
              <div>
                <strong>{e.title}</strong>
                <div>
                  <PhaseCountdown election={e} nowMs={nowMs} />
                </div>
              </div>
              <StatusChip election={e} nowMs={nowMs} />
            </div>
          </article>
        ))}
      </div>
    );
  }

  return (
    <div className="ballot-page">
      {openElections.length > 1 && (
        <div
          className="tabs"
          role="tablist"
          aria-label="Elecciones en votación"
        >
          {openElections.map((e) => (
            <button
              key={e.id}
              role="tab"
              aria-selected={e.id === electionId}
              className={e.id === electionId ? "tab on" : "tab"}
              onClick={() => pickElection(e.id)}
            >
              {e.title}
            </button>
          ))}
        </div>
      )}

      <section className="ballot" aria-labelledby="ballot-title">
        <header className="ballot-head">
          <div
            style={{
              display: "flex",
              justifyContent: "space-between",
              alignItems: "center",
              gap: "12px",
              flexWrap: "wrap",
            }}
          >
            <h1 id="ballot-title" style={{ margin: 0 }}>
              {election?.title}
            </h1>
            <StatusChip election={election} nowMs={nowMs} />
          </div>
          <p style={{ marginBottom: "4px" }}>
            Marca un solo candidato. Tu voto es definitivo y nadie puede
            modificarlo ni borrarlo.
          </p>
          <PhaseCountdown election={election} nowMs={nowMs} />
        </header>

        {justVoted || alreadyVoted ? (
          <div className="stamp-wrap">
            <div className={`stamp ${justVoted ? "pop" : ""}`}>
              <strong>{justVoted ? "Voto registrado" : "Ya votaste"}</strong>
              <span>{election?.title}</span>
            </div>
            <p className="muted">
              {justVoted
                ? "Gracias por participar. Mira cómo va el conteo en Resultados."
                : "Solo se permite un voto por elección."}
            </p>
            <Link className="btn" to="/">
              Ver resultados
            </Link>
          </div>
        ) : candidates.length === 0 ? (
          <p className="muted pad">
            Esta elección no tiene candidatos inscritos.
          </p>
        ) : (
          <>
            <fieldset className="options">
              <legend className="sr-only">Candidatos</legend>
              {candidates.map((c) => {
                const party = partyById[c.partyId];
                return (
                  <label
                    key={c.id}
                    className={`option ${choice === c.id ? "picked" : ""}`}
                  >
                    <input
                      type="radio"
                      name="candidate"
                      value={c.id}
                      checked={choice === c.id}
                      onChange={() => setChoice(c.id)}
                    />
                    <span
                      className="logo"
                      style={{ background: partyColor(party?.acronym) }}
                    >
                      {party?.acronym ?? "—"}
                    </span>
                    <span className="who-is">
                      <strong>{c.name}</strong>
                      <small>{party?.name ?? "Sin partido"}</small>
                    </span>
                    <span className="box" aria-hidden="true">
                      <svg viewBox="0 0 32 32">
                        <path d="M6 17l7 7L27 7" />
                      </svg>
                    </span>
                  </label>
                );
              })}
            </fieldset>

            <ErrorNote error={voteError} />

            <div className="ballot-foot">
              <button
                className="btn big"
                disabled={!choice}
                onClick={() => setConfirming(true)}
              >
                {chosen ? `Votar por ${chosen.name}` : "Elige un candidato"}
              </button>
            </div>
          </>
        )}
      </section>

      {confirming && (
        <div
          className="overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="confirm-title"
        >
          <div className="dialog">
            <h2 id="confirm-title">¿Confirmas tu voto?</h2>
            <p>
              Vas a votar por <strong>{chosen?.name}</strong> (
              {partyById[chosen?.partyId]?.acronym}). Esta acción no se puede
              deshacer.
            </p>
            <div className="row end">
              <button
                className="btn ghost"
                onClick={() => setConfirming(false)}
                disabled={sending}
              >
                Volver
              </button>
              <button className="btn" onClick={submit} disabled={sending}>
                {sending ? "Enviando…" : "Confirmar voto"}
              </button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}

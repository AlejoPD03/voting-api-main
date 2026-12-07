import { useEffect } from "react";
import { Link } from "react-router-dom";
import { api } from "../api.js";
import { fmtDate, partyColor, useAsync } from "../hooks.js";
import {
  Empty,
  ErrorNote,
  Loading,
  PhaseCountdown,
  StatusChip,
  getElectionPhase,
  useClock,
} from "../components/ui.jsx";

const nf = new Intl.NumberFormat("es-CO");

export default function Home() {
  const nowMs = useClock(1000);

  const { data, error, loading, reload } = useAsync(async () => {
    const [elections, candidates, parties, stats] = await Promise.all([
      api.elections.list(),
      api.candidates.list(),
      api.parties.list(),
      api.statistics(),
    ]);
    return { elections, candidates, parties, stats };
  }, []);

  // El conteo se refresca solo cada 15 s
  useEffect(() => {
    const t = setInterval(reload, 15000);
    return () => clearInterval(t);
  }, [reload]);

  if (loading) return <Loading label="Cargando resultados…" />;
  if (!data) return <ErrorNote error={error} onRetry={reload} />;

  const { elections, candidates, parties, stats } = data;
  const partyById = Object.fromEntries(parties.map((p) => [p.id, p]));
  const participation = stats.totalVoters
    ? (stats.votersWhoVoted / stats.totalVoters) * 100
    : 0;

  // Ordena las elecciones: primero En votacion, luego Preparacion y al final Cerradas (siempre visibles)
  const phasePriority = { VOTING: 0, PREPARATION: 1, CLOSED: 2 };
  const orderedElections = [...elections].sort((a, b) => {
    const pa = phasePriority[getElectionPhase(a, nowMs)] ?? 3;
    const pb = phasePriority[getElectionPhase(b, nowMs)] ?? 3;
    return pa - pb;
  });

  return (
    <>
      <section className="hero">
        <div>
          <h1>Resultados de las votaciones</h1>
          <p className="lead">
            El conteo se actualiza solo. Cada elección pasa por preparación,
            votación y cierre automático, manteniendo sus resultados públicos.
          </p>
          <div className="hero-actions">
            <Link className="btn big" to="/votar">
              Ir a votar
            </Link>
          </div>
        </div>

        <dl className="ledger" aria-label="Resumen general">
          <div>
            <dt>Votos emitidos</dt>
            <dd>{nf.format(stats.totalVotes)}</dd>
          </div>
          <div>
            <dt>Votantes inscritos</dt>
            <dd>{nf.format(stats.totalVoters)}</dd>
          </div>
          <div>
            <dt>Participación</dt>
            <dd>{participation.toFixed(1)}%</dd>
            <div className="meter" aria-hidden="true">
              <i style={{ width: `${participation}%` }} />
            </div>
          </div>
        </dl>
      </section>

      <ErrorNote error={error} />

      {orderedElections.length === 0 ? (
        <Empty title="Aún no hay elecciones">
          Un administrador debe crear la primera elección desde el panel de
          administración.
        </Empty>
      ) : (
        <div className="stack">
          {orderedElections.map((election) => {
            const phase = getElectionPhase(election, nowMs);
            const list = candidates
              .filter((c) => c.electionId === election.id)
              .sort((a, b) => b.votes - a.votes);
            const total = list.reduce((sum, c) => sum + c.votes, 0);
            const leaderVotes = list[0]?.votes ?? 0;

            return (
              <article className="card election" key={election.id}>
                <header className="card-head">
                  <div>
                    <h2>{election.title}</h2>
                    <p className="muted">
                      Votación: {fmtDate(election.startDate)} a{" "}
                      {fmtDate(election.endDate)}
                    </p>
                    <PhaseCountdown election={election} nowMs={nowMs} />
                  </div>
                  <StatusChip election={election} nowMs={nowMs} />
                </header>

                {phase === "PREPARATION" && (
                  <p className="muted" style={{ marginTop: 0 }}>
                    En fase de preparación: el administrador está inscribiendo
                    los candidatos. Todavía no se reciben votos.
                  </p>
                )}

                {list.length === 0 ? (
                  <p className="muted">
                    Esta elección todavía no tiene candidatos.
                  </p>
                ) : (
                  <ol className="bars">
                    {list.map((c, i) => {
                      const party = partyById[c.partyId];
                      const pct = total ? (c.votes / total) * 100 : 0;
                      const color = partyColor(party?.acronym);
                      const leading =
                        total > 0 && i === 0 && c.votes === leaderVotes;
                      return (
                        <li key={c.id} className={leading ? "leading" : ""}>
                          <div className="bar-top">
                            <span className="tag" style={{ background: color }}>
                              {party?.acronym ?? "—"}
                            </span>
                            <span className="bar-name">{c.name}</span>
                            <span className="bar-num">
                              {nf.format(c.votes)}{" "}
                              <small>{pct.toFixed(1)}%</small>
                            </span>
                          </div>
                          <div className="track">
                            <i
                              style={{ width: `${pct}%`, background: color }}
                            />
                          </div>
                        </li>
                      );
                    })}
                  </ol>
                )}

                <footer className="muted small-text">
                  {nf.format(total)} {total === 1 ? "voto" : "votos"} en esta
                  elección
                  {phase === "CLOSED" ? " · Resultado definitivo" : ""}
                </footer>
              </article>
            );
          })}
        </div>
      )}
    </>
  );
}

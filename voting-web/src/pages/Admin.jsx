import { useEffect, useState } from "react";
import { api } from "../api.js";
import { fmtDate, useAsync } from "../hooks.js";
import {
  Empty,
  ErrorNote,
  Loading,
  PhaseCountdown,
  StatusChip,
  getElectionPhase,
  useClock,
} from "../components/ui.jsx";

/**
 * Formatea una fecha JS al formato exacto que espera <input type="datetime-local" step="1">
 * y LocalDateTime en Spring Boot: "YYYY-MM-DDTHH:mm:ss".
 */
function toDateTimeLocalString(date) {
  const pad = (n) => String(n).padStart(2, "0");
  return `${date.getFullYear()}-${pad(date.getMonth() + 1)}-${pad(date.getDate())}T${pad(
    date.getHours(),
  )}:${pad(date.getMinutes())}:${pad(date.getSeconds())}`;
}

/**
 * Etiqueta visual del estado de aprobacion de un votante.
 */
function ApprovalBadge({ status, reason }) {
  const normalized = String(status || "APPROVED").toUpperCase();

  if (normalized === "PENDING") {
    return (
      <span
        className="chip"
        style={{
          background: "rgba(245, 158, 11, 0.16)",
          color: "#b45309",
          border: "1px solid rgba(245, 158, 11, 0.45)",
        }}
      >
        Pendiente
      </span>
    );
  }

  if (normalized === "REJECTED") {
    return (
      <div
        style={{
          display: "flex",
          flexDirection: "column",
          gap: "3px",
          alignItems: "flex-start",
        }}
      >
        <span className="chip off" title={reason || ""}>
          Rechazado
        </span>
        {reason && (
          <span
            className="muted"
            style={{ fontSize: "0.78rem", maxWidth: "220px" }}
          >
            {reason}
          </span>
        )}
      </div>
    );
  }

  return <span className="chip on">Aprobado</span>;
}

/**
 * Evalua si un registro puede eliminarse segun las reglas electorales en tiempo real.
 */
function getDeletePermission(tabId, row, lists, nowMs) {
  if (tabId === "elections") {
    const phase = getElectionPhase(row, nowMs);
    if (phase !== "CLOSED") {
      return {
        allowed: false,
        reason:
          "Solo se puede archivar cuando la elección haya terminado (Cerrada).",
      };
    }
    return { allowed: true, label: "Archivar" };
  }

  if (tabId === "candidates") {
    const election = lists.elections.find((e) => e.id === row.electionId);
    const phase = election ? getElectionPhase(election, nowMs) : "CLOSED";
    if (phase !== "PREPARATION") {
      return {
        allowed: false,
        reason:
          "No se pueden eliminar candidatos fuera de la fase de preparación.",
      };
    }
    return { allowed: true, label: "Eliminar" };
  }

  if (tabId === "parties") {
    const linkedCandidates = lists.candidates.filter(
      (c) => c.partyId === row.id,
    );
    const hasLockedElection = linkedCandidates.some((c) => {
      const election = lists.elections.find((e) => e.id === c.electionId);
      return !election || getElectionPhase(election, nowMs) !== "PREPARATION";
    });
    if (hasLockedElection) {
      return {
        allowed: false,
        reason:
          "Partido bloqueado porque participa en elecciones fuera de preparación.",
      };
    }
    if (linkedCandidates.length > 0) {
      return {
        allowed: false,
        reason:
          "Elimina primero los candidatos de este partido antes de borrarlo.",
      };
    }
    return { allowed: true, label: "Eliminar" };
  }

  if (tabId === "voters") {
    const hasVotesInAudit = (lists.votes || []).some(
      (v) => v.voterId === row.id,
    );
    if (row.hasVoted || hasVotesInAudit) {
      return {
        allowed: false,
        reason:
          "No se puede eliminar un votante que ya emitió su voto (auditoría protegida).",
      };
    }
    return { allowed: true, label: "Eliminar" };
  }

  return { allowed: true, label: "Eliminar" };
}

const TABS = [
  {
    id: "elections",
    label: "Elecciones",
    resource: api.elections,
    helpText:
      "Al crear la elección inicia en Preparación hasta la fecha de Inicio de votación. Luego pasa sola a En votación y al cumplirse el Fin cambia automáticamente a Cerrada.",
    columns: [
      { label: "Título", render: (r) => r.title },
      { label: "Inicio votación", render: (r) => fmtDate(r.startDate) },
      { label: "Fin votación", render: (r) => fmtDate(r.endDate) },
      {
        label: "Fase actual",
        render: (r, _L, nowMs) => (
          <div
            style={{
              display: "flex",
              flexDirection: "column",
              gap: "4px",
              alignItems: "flex-start",
            }}
          >
            <StatusChip election={r} nowMs={nowMs} />
            <PhaseCountdown election={r} nowMs={nowMs} />
          </div>
        ),
      },
    ],
    fields: [
      { name: "title", label: "Título de la elección" },
      {
        name: "startDate",
        label: "Inicio de votación (fin de preparación)",
        type: "datetime-local",
        step: "1",
      },
      {
        name: "endDate",
        label: "Fin de votación (cierre automático)",
        type: "datetime-local",
        step: "1",
      },
    ],
  },
  {
    id: "parties",
    label: "Partidos",
    resource: api.parties,
    columns: [
      { label: "Siglas", render: (r) => <strong>{r.acronym}</strong> },
      { label: "Nombre", render: (r) => r.name },
    ],
    fields: [
      { name: "name", label: "Nombre del partido" },
      { name: "acronym", label: "Siglas" },
    ],
  },
  {
    id: "candidates",
    label: "Candidatos",
    resource: api.candidates,
    helpText:
      "Solo se pueden agregar o retirar candidatos en elecciones que estén actualmente en fase de Preparación.",
    columns: [
      { label: "Nombre", render: (r) => r.name },
      {
        label: "Partido",
        render: (r, L) =>
          L.parties.find((p) => p.id === r.partyId)?.acronym ?? "—",
      },
      {
        label: "Elección",
        render: (r, L, nowMs) => {
          const election = L.elections.find((e) => e.id === r.electionId);
          if (!election) return "— (Archivada)";
          return (
            <div
              style={{
                display: "flex",
                alignItems: "center",
                gap: "8px",
                flexWrap: "wrap",
              }}
            >
              <span>{election.title}</span>
              <StatusChip election={election} nowMs={nowMs} />
            </div>
          );
        },
      },
      { label: "Votos", render: (r) => r.votes },
    ],
    fields: [
      { name: "name", label: "Nombre del candidato" },
      {
        name: "partyId",
        label: "Partido",
        type: "select",
        options: (L) =>
          L.parties.map((p) => ({
            value: p.id,
            label: `${p.acronym} · ${p.name}`,
          })),
      },
      {
        name: "electionId",
        label: "Elección (solo en Preparación)",
        type: "select",
        options: (L, nowMs) =>
          L.elections
            .filter((e) => getElectionPhase(e, nowMs) === "PREPARATION")
            .map((e) => ({ value: e.id, label: e.title })),
      },
    ],
  },
  {
    id: "voters",
    label: "Votantes",
    resource: api.voters,
    helpText:
      "Los ciudadanos que se registran por su cuenta quedan en estado Pendiente hasta que revises su foto de cédula y los apruebes o rechaces. Solo se pueden eliminar votantes que aún no hayan votado.",
    columns: [
      { label: "Nombre", render: (r) => r.name },
      { label: "Correo", render: (r) => r.email },
      { label: "Cédula", render: (r) => r.documentNumber || "—" },
      {
        label: "Verificación",
        render: (r) => (
          <ApprovalBadge status={r.approvalStatus} reason={r.rejectionReason} />
        ),
      },
      { label: "Ha votado", render: (r) => (r.hasVoted ? "Sí" : "No") },
    ],
    fields: [
      { name: "name", label: "Nombre" },
      { name: "email", label: "Correo", type: "email" },
    ],
  },
  {
    id: "votes",
    label: "Votos",
    readOnly: true,
    helpText:
      "Auditoría de solo lectura: los votos son inmutables y ningún administrador puede modificarlos ni eliminarlos.",
    resource: { list: () => api.votes.list() },
    columns: [
      { label: "Fecha", render: (r) => fmtDate(r.createdAt) },
      {
        label: "Votante",
        render: (r, L) =>
          L.voters.find((v) => v.id === r.voterId)?.email ?? r.voterId,
      },
      {
        label: "Candidato",
        render: (r, L) =>
          L.candidates.find((c) => c.id === r.candidateId)?.name ?? "—",
      },
      {
        label: "Elección",
        render: (r, L) =>
          L.elections.find((e) => e.id === r.electionId)?.title ?? "Archivada",
      },
    ],
    fields: [],
  },
];

export default function Admin() {
  const nowMs = useClock(1000);
  const [tabId, setTabId] = useState("elections");
  const tab = TABS.find((t) => t.id === tabId);

  const {
    data: lists,
    error,
    loading,
    reload,
  } = useAsync(async () => {
    const [elections, parties, candidates, voters, votes] = await Promise.all([
      api.elections.list(),
      api.parties.list(),
      api.candidates.list(),
      api.voters.list(),
      api.votes.list(),
    ]);
    return { elections, parties, candidates, voters, votes };
  }, []);

  return (
    <div>
      <h1>Administración</h1>
      <div className="tabs" role="tablist">
        {TABS.map((t) => {
          const pendingCount =
            t.id === "voters" && lists
              ? lists.voters.filter((v) => v.approvalStatus === "PENDING")
                  .length
              : 0;
          return (
            <button
              key={t.id}
              role="tab"
              aria-selected={t.id === tabId}
              className={t.id === tabId ? "tab on" : "tab"}
              onClick={() => setTabId(t.id)}
            >
              {t.label}
              {lists && <span className="count">{lists[t.id].length}</span>}
              {pendingCount > 0 && (
                <span
                  className="count"
                  title={`${pendingCount} pendientes de revisión`}
                  style={{
                    background: "#f59e0b",
                    color: "#ffffff",
                    marginLeft: "4px",
                  }}
                >
                  {pendingCount}
                </span>
              )}
            </button>
          );
        })}
      </div>

      {loading && <Loading />}
      {!lists && !loading && <ErrorNote error={error} onRetry={reload} />}
      {lists && (
        <Panel
          key={tab.id}
          tab={tab}
          lists={lists}
          reload={reload}
          nowMs={nowMs}
        />
      )}
    </div>
  );
}

function Panel({ tab, lists, reload, nowMs }) {
  // En la pestana Votantes muestra primero las solicitudes PENDING para facilitar la revision
  const rows =
    tab.id === "voters"
      ? [...lists[tab.id]].sort((a, b) => {
          const order = { PENDING: 0, REJECTED: 1, APPROVED: 2 };
          const oa = order[a.approvalStatus || "APPROVED"] ?? 2;
          const ob = order[b.approvalStatus || "APPROVED"] ?? 2;
          return oa - ob;
        })
      : lists[tab.id];

  const empty = Object.fromEntries(tab.fields.map((f) => [f.name, ""]));
  const [form, setForm] = useState(empty);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);
  const [pendingDelete, setPendingDelete] = useState(null);
  const [deleting, setDeleting] = useState(false);
  const [reviewingVoter, setReviewingVoter] = useState(null);

  const fillQuickTestDates = () => {
    const now = new Date();
    const start = new Date(now.getTime() + 60 * 1000);
    const end = new Date(now.getTime() + 3 * 60 * 1000);
    setForm((prev) => ({
      ...prev,
      startDate: toDateTimeLocalString(start),
      endDate: toDateTimeLocalString(end),
    }));
  };

  const submit = async (e) => {
    e.preventDefault();
    setError(null);
    setBusy(true);
    try {
      await tab.resource.create({ ...form });
      setForm(empty);
      await reload();
    } catch (err) {
      setError(err);
    } finally {
      setBusy(false);
    }
  };

  const confirmRemove = async () => {
    if (!pendingDelete) return;
    setDeleting(true);
    setError(null);
    try {
      await tab.resource.remove(pendingDelete.id);
      setPendingDelete(null);
      await reload();
    } catch (err) {
      setError(err);
      setPendingDelete(null);
    } finally {
      setDeleting(false);
    }
  };

  const hasPrepElections = lists.elections.some(
    (e) => getElectionPhase(e, nowMs) === "PREPARATION",
  );

  return (
    <>
      <div className="admin-grid">
        {!tab.readOnly && (
          <form className="card form" onSubmit={submit}>
            <h2>Agregar</h2>
            {tab.helpText && (
              <p
                className="muted"
                style={{ fontSize: "0.88rem", marginTop: 0 }}
              >
                {tab.helpText}
              </p>
            )}

            {tab.id === "elections" && (
              <button
                type="button"
                className="btn small ghost"
                onClick={fillQuickTestDates}
                style={{ alignSelf: "flex-start" }}
              >
                Prueba rápida (1 min prep + 2 min voto)
              </button>
            )}

            {tab.id === "candidates" && !hasPrepElections && (
              <div className="note" role="status">
                No hay elecciones en fase de preparación. Crea una elección
                primero para poder inscribir candidatos.
              </div>
            )}

            {tab.fields.map((f) => {
              const opts = f.type === "select" ? f.options(lists, nowMs) : [];
              return (
                <label key={f.name}>
                  {f.label}
                  {f.type === "select" ? (
                    <select
                      required={f.required !== false}
                      value={form[f.name]}
                      onChange={(e) =>
                        setForm({ ...form, [f.name]: e.target.value })
                      }
                    >
                      <option value="">
                        {opts.length === 0
                          ? "Sin opciones disponibles"
                          : f.required === false
                            ? "Por defecto"
                            : "Selecciona…"}
                      </option>
                      {opts.map((o) => (
                        <option key={o.value} value={o.value}>
                          {o.label}
                        </option>
                      ))}
                    </select>
                  ) : (
                    <input
                      type={f.type || "text"}
                      step={f.step}
                      required={f.required !== false}
                      value={form[f.name]}
                      onChange={(e) =>
                        setForm({ ...form, [f.name]: e.target.value })
                      }
                    />
                  )}
                </label>
              );
            })}

            <ErrorNote error={error} />
            <button
              className="btn"
              disabled={busy || (tab.id === "candidates" && !hasPrepElections)}
            >
              {busy ? "Guardando…" : "Guardar"}
            </button>
          </form>
        )}

        <div className="card table-card">
          {tab.readOnly && tab.helpText && (
            <p className="muted" style={{ marginTop: 0 }}>
              {tab.helpText}
            </p>
          )}
          <ErrorNote error={error} />

          {rows.length === 0 ? (
            <Empty title="Sin registros">
              Todavía no hay nada en esta sección.
            </Empty>
          ) : (
            <div className="table-wrap">
              <table>
                <thead>
                  <tr>
                    {tab.columns.map((c) => (
                      <th key={c.label}>{c.label}</th>
                    ))}
                    {!tab.readOnly && (
                      <th>
                        <span className="sr-only">Acciones</span>
                      </th>
                    )}
                  </tr>
                </thead>
                <tbody>
                  {rows.map((r) => {
                    const perm = !tab.readOnly
                      ? getDeletePermission(tab.id, r, lists, nowMs)
                      : { allowed: false };
                    return (
                      <tr key={r.id}>
                        {tab.columns.map((c) => (
                          <td key={c.label}>{c.render(r, lists, nowMs)}</td>
                        ))}
                        {!tab.readOnly && (
                          <td className="right">
                            <div
                              style={{
                                display: "inline-flex",
                                gap: "6px",
                                flexWrap: "wrap",
                                justifyContent: "flex-end",
                              }}
                            >
                              {tab.id === "voters" && (
                                <button
                                  type="button"
                                  className={
                                    r.approvalStatus === "PENDING"
                                      ? "btn small"
                                      : "btn small ghost"
                                  }
                                  onClick={() => setReviewingVoter(r)}
                                >
                                  {r.approvalStatus === "PENDING"
                                    ? "Revisar"
                                    : "Ver cédula"}
                                </button>
                              )}
                              <button
                                type="button"
                                className="btn small danger"
                                disabled={!perm.allowed}
                                title={perm.reason || ""}
                                onClick={() => setPendingDelete(r)}
                              >
                                {perm.allowed ? perm.label : "Bloqueado"}
                              </button>
                            </div>
                          </td>
                        )}
                      </tr>
                    );
                  })}
                </tbody>
              </table>
            </div>
          )}
        </div>
      </div>

      {reviewingVoter && (
        <VoterReviewDialog
          voter={reviewingVoter}
          onClose={() => setReviewingVoter(null)}
          onReviewed={async () => {
            setReviewingVoter(null);
            await reload();
          }}
        />
      )}

      {pendingDelete && (
        <div
          className="overlay"
          role="dialog"
          aria-modal="true"
          aria-labelledby="delete-title"
        >
          <div className="dialog">
            <h2 id="delete-title">
              {tab.id === "elections"
                ? "¿Archivar elección cerrada?"
                : "¿Eliminar este registro?"}
            </h2>
            <p>
              {tab.id === "elections"
                ? `La elección "${pendingDelete.title}" se ocultará de la vista principal mediante borrado lógico, pero todos sus votos permanecerán guardados en la base de datos para auditoría.`
                : tab.id === "voters"
                  ? `Se eliminará a "${pendingDelete.name}" (${pendingDelete.email}) junto con su cuenta de acceso, permitiendo que vuelva a registrarse si lo necesita.`
                  : "Esta acción eliminará el registro seleccionado."}
            </p>
            <div className="row end">
              <button
                type="button"
                className="btn ghost"
                disabled={deleting}
                onClick={() => setPendingDelete(null)}
              >
                Cancelar
              </button>
              <button
                type="button"
                className="btn danger"
                disabled={deleting}
                onClick={confirmRemove}
              >
                {deleting
                  ? "Procesando…"
                  : tab.id === "elections"
                    ? "Archivar elección"
                    : "Eliminar"}
              </button>
            </div>
          </div>
        </div>
      )}
    </>
  );
}

/**
 * Modal de revision de identidad: carga la foto de cedula desde GET /voters/{id}/photo
 * y permite aprobar o rechazar con motivo mediante POST /voters/{id}/review.
 */
function VoterReviewDialog({ voter, onClose, onReviewed }) {
  const [photoInfo, setPhotoInfo] = useState(null);
  const [loadingPhoto, setLoadingPhoto] = useState(true);
  const [photoError, setPhotoError] = useState(null);

  const [reason, setReason] = useState(voter.rejectionReason || "");
  const [actionError, setActionError] = useState(null);
  const [submitting, setSubmitting] = useState(false);

  useEffect(() => {
    let active = true;
    setLoadingPhoto(true);
    setPhotoError(null);

    api.voters
      .getPhoto(voter.id)
      .then((res) => {
        if (active) setPhotoInfo(res);
      })
      .catch((err) => {
        if (active) setPhotoError(err);
      })
      .finally(() => {
        if (active) setLoadingPhoto(false);
      });

    return () => {
      active = false;
    };
  }, [voter.id]);

  const handleDecision = async (approved) => {
    setActionError(null);
    const cleanReason = reason.trim();

    if (!approved && !cleanReason) {
      setActionError(
        new Error(
          "Escribe el motivo del rechazo antes de rechazar esta solicitud.",
        ),
      );
      return;
    }

    setSubmitting(true);
    try {
      await api.voters.review(voter.id, {
        approved,
        reason: approved ? null : cleanReason,
      });
      await onReviewed();
    } catch (err) {
      setActionError(err);
    } finally {
      setSubmitting(false);
    }
  };

  return (
    <div
      className="overlay"
      role="dialog"
      aria-modal="true"
      aria-labelledby="review-voter-title"
    >
      <div className="dialog" style={{ maxWidth: "580px", width: "95%" }}>
        <div
          style={{
            display: "flex",
            justifyContent: "space-between",
            alignItems: "center",
            gap: "12px",
          }}
        >
          <h2 id="review-voter-title" style={{ margin: 0 }}>
            Verificación de votante
          </h2>
          <ApprovalBadge status={voter.approvalStatus} />
        </div>

        <div style={{ margin: "12px 0", fontSize: "0.94rem", lineHeight: 1.5 }}>
          <div>
            <strong>Nombre:</strong> {voter.name}
          </div>
          <div>
            <strong>Correo:</strong> {voter.email}
          </div>
          <div>
            <strong>Número de cédula:</strong>{" "}
            {voter.documentNumber || "No registrada"}
          </div>
          {voter.reviewedBy && (
            <div
              className="muted"
              style={{ fontSize: "0.82rem", marginTop: "4px" }}
            >
              Última revisión por {voter.reviewedBy} (
              {fmtDate(voter.reviewedAt)})
            </div>
          )}
        </div>

        {/* Visor de foto de la cedula */}
        <div
          style={{
            margin: "14px 0",
            padding: "10px",
            borderRadius: "10px",
            border: "1px solid rgba(148, 163, 184, 0.35)",
            background: "rgba(15, 23, 42, 0.06)",
            textAlign: "center",
          }}
        >
          {loadingPhoto ? (
            <Loading label="Cargando foto de cédula…" />
          ) : photoError ? (
            <ErrorNote error={photoError} />
          ) : photoInfo?.idPhotoData ? (
            <img
              src={photoInfo.idPhotoData}
              alt={`Cédula de ${voter.name}`}
              style={{
                maxWidth: "100%",
                maxHeight: "300px",
                objectFit: "contain",
                borderRadius: "6px",
                background: "#0f172a",
              }}
            />
          ) : (
            <p className="muted" style={{ margin: "12px 0" }}>
              Este votante fue registrado antes de la verificación por foto o
              creado directamente por un administrador.
            </p>
          )}
        </div>

        <label style={{ display: "block", marginBottom: "10px" }}>
          Motivo de rechazo (obligatorio solo si vas a rechazar)
          <input
            type="text"
            placeholder="Ej. Foto borrosa o el número de cédula no coincide"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            disabled={submitting}
            style={{ width: "100%", marginTop: "6px" }}
          />
        </label>

        <ErrorNote error={actionError} />

        <div
          className="row end"
          style={{ marginTop: "14px", flexWrap: "wrap", gap: "8px" }}
        >
          <button
            type="button"
            className="btn ghost"
            onClick={onClose}
            disabled={submitting}
          >
            Cerrar
          </button>
          <button
            type="button"
            className="btn danger"
            onClick={() => handleDecision(false)}
            disabled={submitting}
          >
            {submitting ? "Guardando…" : "Rechazar"}
          </button>
          <button
            type="button"
            className="btn"
            onClick={() => handleDecision(true)}
            disabled={submitting}
          >
            {submitting ? "Guardando…" : "Aprobar votante"}
          </button>
        </div>
      </div>
    </div>
  );
}

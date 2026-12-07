import { useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useAuth } from "../auth.jsx";
import { ErrorNote } from "../components/ui.jsx";
import TurnstileWidget from "../components/TurnstileWidget.jsx";

const MAX_PHOTO_BYTES = 2 * 1024 * 1024; // 2 MB
const ALLOWED_MIME_TYPES = ["image/jpeg", "image/png", "image/webp"];

function formatBytes(bytes) {
  if (bytes < 1024) return `${bytes} B`;
  if (bytes < 1024 * 1024) return `${(bytes / 1024).toFixed(1)} KB`;
  return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
}

export default function Register() {
  const { register } = useAuth();
  const navigate = useNavigate();
  const fileInputRef = useRef(null);

  const [form, setForm] = useState({
    name: "",
    email: "",
    password: "",
    documentNumber: "",
    // Defensa 1 anti-bots (Honeypot): permanece vacio para usuarios humanos
    website: "",
  });

  const [idPhotoData, setIdPhotoData] = useState("");
  const [photoMeta, setPhotoMeta] = useState(null);
  const [captchaToken, setCaptchaToken] = useState("");
  const [captchaResetKey, setCaptchaResetKey] = useState(0);
  const [error, setError] = useState(null);
  const [busy, setBusy] = useState(false);

  const handlePhotoChange = (e) => {
    setError(null);
    const file = e.target.files?.[0];
    if (!file) return;

    if (!ALLOWED_MIME_TYPES.includes(file.type)) {
      setError(
        new Error("Formato no permitido. Sube una foto en JPG, PNG o WEBP."),
      );
      e.target.value = "";
      return;
    }

    if (file.size > MAX_PHOTO_BYTES) {
      setError(
        new Error(
          `La imagen pesa ${formatBytes(file.size)} y supera el máximo permitido de 2 MB.`,
        ),
      );
      e.target.value = "";
      return;
    }

    const reader = new FileReader();
    reader.onload = () => {
      setIdPhotoData(String(reader.result || ""));
      setPhotoMeta({ name: file.name, size: file.size });
    };
    reader.onerror = () => {
      setError(
        new Error(
          "No se pudo leer el archivo seleccionado. Intenta con otra imagen.",
        ),
      );
    };
    reader.readAsDataURL(file);
  };

  const clearPhoto = () => {
    setIdPhotoData("");
    setPhotoMeta(null);
    if (fileInputRef.current) fileInputRef.current.value = "";
  };

  const submit = async (e) => {
    e.preventDefault();
    setError(null);

    const cleanDoc = form.documentNumber.trim();
    if (!/^[0-9]{6,15}$/.test(cleanDoc)) {
      setError(
        new Error(
          "La cédula debe tener entre 6 y 15 dígitos numéricos (sin puntos ni espacios).",
        ),
      );
      return;
    }

    if (!idPhotoData) {
      setError(
        new Error(
          "Debes adjuntar una foto clara de tu cédula para verificación.",
        ),
      );
      return;
    }

    if (!captchaToken) {
      setError(
        new Error("Completa la verificación CAPTCHA antes de continuar."),
      );
      return;
    }

    setBusy(true);
    try {
      await register({
        name: form.name.trim(),
        email: form.email.trim(),
        password: form.password,
        documentNumber: cleanDoc,
        idPhotoData,
        captchaToken,
        website: form.website,
      });
      // Redirige a /votar donde vera su estado PENDING mientras el admin revisa su cedula
      navigate("/votar", { replace: true });
    } catch (err) {
      setError(err);
      // Reinicia Turnstile porque los tokens CAPTCHA son de un solo uso
      setCaptchaToken("");
      setCaptchaResetKey((k) => k + 1);
    } finally {
      setBusy(false);
    }
  };

  return (
    <div style={{ maxWidth: "520px", margin: "0 auto" }}>
      <form className="card form" onSubmit={submit}>
        <div>
          <h1 style={{ marginTop: 0 }}>Registro de votante</h1>
          <p className="muted" style={{ marginBottom: 0 }}>
            Para garantizar que cada ciudadano vote una sola vez, tu cédula será
            verificada por un administrador antes de habilitar tu tarjetón.
          </p>
        </div>

        <label>
          Nombre completo
          <input
            type="text"
            required
            autoComplete="name"
            placeholder="Ej. Laura Gómez"
            value={form.name}
            onChange={(e) => setForm({ ...form, name: e.target.value })}
          />
        </label>

        <label>
          Número de cédula
          <input
            type="text"
            inputMode="numeric"
            required
            minLength={6}
            maxLength={15}
            placeholder="Solo dígitos, sin puntos ni guiones"
            value={form.documentNumber}
            onChange={(e) =>
              setForm({
                ...form,
                documentNumber: e.target.value.replace(/[^0-9]/g, ""),
              })
            }
          />
        </label>

        <label>
          Correo electrónico
          <input
            type="email"
            required
            autoComplete="email"
            placeholder="tu@correo.com"
            value={form.email}
            onChange={(e) => setForm({ ...form, email: e.target.value })}
          />
        </label>

        <label>
          Contraseña (mínimo 6 caracteres)
          <input
            type="password"
            required
            minLength={6}
            autoComplete="new-password"
            value={form.password}
            onChange={(e) => setForm({ ...form, password: e.target.value })}
          />
        </label>

        {/* Carga y vista previa de la foto de la cedula */}
        <div>
          <label
            htmlFor="id-photo-input"
            style={{ display: "block", marginBottom: "6px" }}
          >
            Foto de la cédula (JPG, PNG o WEBP · máximo 2 MB)
          </label>
          <input
            ref={fileInputRef}
            id="id-photo-input"
            type="file"
            accept="image/jpeg,image/png,image/webp"
            onChange={handlePhotoChange}
          />

          {idPhotoData && (
            <div
              style={{
                marginTop: "10px",
                padding: "10px",
                borderRadius: "10px",
                border: "1px solid rgba(148, 163, 184, 0.35)",
                background: "rgba(148, 163, 184, 0.08)",
              }}
            >
              <img
                src={idPhotoData}
                alt="Vista previa de tu cédula"
                style={{
                  display: "block",
                  width: "100%",
                  maxHeight: "220px",
                  objectFit: "contain",
                  borderRadius: "6px",
                  background: "#0f172a",
                }}
              />
              <div
                style={{
                  display: "flex",
                  justifyContent: "space-between",
                  alignItems: "center",
                  gap: "8px",
                  marginTop: "8px",
                  flexWrap: "wrap",
                }}
              >
                <span className="muted" style={{ fontSize: "0.82rem" }}>
                  {photoMeta?.name} ({formatBytes(photoMeta?.size || 0)})
                </span>
                <button
                  type="button"
                  className="btn small ghost"
                  onClick={clearPhoto}
                  disabled={busy}
                >
                  Cambiar foto
                </button>
              </div>
            </div>
          )}
        </div>

        {/* Defensa 1 anti-bots (Honeypot): invisible para humanos, trampa para bots */}
        <div
          aria-hidden="true"
          style={{
            position: "absolute",
            left: "-9999px",
            width: "1px",
            height: "1px",
            overflow: "hidden",
          }}
        >
          <label htmlFor="website-hp">Sitio web</label>
          <input
            id="website-hp"
            name="website"
            type="text"
            tabIndex={-1}
            autoComplete="off"
            value={form.website}
            onChange={(e) => setForm({ ...form, website: e.target.value })}
          />
        </div>

        {/* Defensa 3 anti-bots: CAPTCHA Cloudflare Turnstile */}
        <div>
          <span
            style={{
              display: "block",
              marginBottom: "6px",
              fontSize: "0.9rem",
            }}
          >
            Verificación de seguridad
          </span>
          <TurnstileWidget
            resetKey={captchaResetKey}
            onVerify={(token) => {
              setCaptchaToken(token);
              setError(null);
            }}
            onExpire={() => setCaptchaToken("")}
            onError={() => setCaptchaToken("")}
          />
        </div>

        <ErrorNote error={error} />

        <button className="btn big" type="submit" disabled={busy}>
          {busy ? "Enviando solicitud…" : "Solicitar registro"}
        </button>

        <p className="muted" style={{ textAlign: "center", margin: 0 }}>
          ¿Ya tienes cuenta? <Link to="/login">Inicia sesión</Link>
        </p>
      </form>
    </div>
  );
}

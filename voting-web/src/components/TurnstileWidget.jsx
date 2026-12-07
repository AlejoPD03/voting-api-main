import { useEffect, useRef, useState } from "react";

const SCRIPT_ID = "cf-turnstile-script";
const SCRIPT_SRC =
  "https://challenges.cloudflare.com/turnstile/v0/api.js?render=explicit";

// Clave publica oficial de pruebas de Cloudflare (siempre aprueba en localhost).
// En produccion, define VITE_TURNSTILE_SITE_KEY en voting-web/.env
const DEFAULT_SITE_KEY =
  import.meta.env.VITE_TURNSTILE_SITE_KEY || "1x00000000000000000000AA";

let scriptLoadPromise = null;

function loadTurnstileScript() {
  if (typeof window === "undefined")
    return Promise.reject(new Error("No browser"));
  if (window.turnstile) return Promise.resolve(window.turnstile);

  if (!scriptLoadPromise) {
    scriptLoadPromise = new Promise((resolve, reject) => {
      const existing = document.getElementById(SCRIPT_ID);
      if (existing) {
        existing.addEventListener("load", () => resolve(window.turnstile));
        existing.addEventListener("error", () =>
          reject(new Error("No se pudo cargar Cloudflare Turnstile")),
        );
        return;
      }

      const script = document.createElement("script");
      script.id = SCRIPT_ID;
      script.src = SCRIPT_SRC;
      script.async = true;
      script.defer = true;
      script.onload = () => {
        if (window.turnstile) {
          resolve(window.turnstile);
        } else {
          reject(
            new Error("Cloudflare Turnstile no se inicializó correctamente"),
          );
        }
      };
      script.onerror = () => {
        scriptLoadPromise = null;
        reject(
          new Error("No se pudo cargar el widget CAPTCHA. Revisa tu conexión."),
        );
      };
      document.head.appendChild(script);
    });
  }

  return scriptLoadPromise;
}

/**
 * Renderiza el reto anti-bots Cloudflare Turnstile de forma segura con React StrictMode.
 * Incrementa `resetKey` desde el padre cuando necesites reiniciar el reto.
 */
export default function TurnstileWidget({
  siteKey = DEFAULT_SITE_KEY,
  resetKey = 0,
  onVerify,
  onExpire,
  onError,
}) {
  const containerRef = useRef(null);
  const widgetIdRef = useRef(null);
  const [loadError, setLoadError] = useState(null);

  const callbacksRef = useRef({ onVerify, onExpire, onError });
  callbacksRef.current = { onVerify, onExpire, onError };

  useEffect(() => {
    let cancelled = false;
    setLoadError(null);

    loadTurnstileScript()
      .then((turnstile) => {
        if (cancelled || !containerRef.current) return;

        if (widgetIdRef.current !== null) {
          try {
            turnstile.remove(widgetIdRef.current);
          } catch {
            /* ignorar si ya fue removido */
          }
          widgetIdRef.current = null;
        }
        containerRef.current.innerHTML = "";

        widgetIdRef.current = turnstile.render(containerRef.current, {
          sitekey: siteKey,
          theme: "auto",
          language: "es",
          callback: (token) => {
            callbacksRef.current.onVerify?.(token);
          },
          "expired-callback": () => {
            callbacksRef.current.onExpire?.();
          },
          "error-callback": () => {
            callbacksRef.current.onError?.();
          },
        });
      })
      .catch((err) => {
        if (!cancelled) {
          setLoadError(err.message);
          callbacksRef.current.onError?.();
        }
      });

    return () => {
      cancelled = true;
      if (widgetIdRef.current !== null && window.turnstile) {
        try {
          window.turnstile.remove(widgetIdRef.current);
        } catch {
          /* ignorar */
        }
        widgetIdRef.current = null;
      }
    };
  }, [siteKey, resetKey]);

  return (
    <div>
      <div ref={containerRef} />
      {loadError && (
        <p
          className="muted"
          style={{ color: "#b91c1c", fontSize: "0.85rem", marginTop: "6px" }}
        >
          {loadError}
        </p>
      )}
    </div>
  );
}

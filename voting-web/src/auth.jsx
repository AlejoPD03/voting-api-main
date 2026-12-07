import {
  createContext,
  useCallback,
  useContext,
  useEffect,
  useState,
} from "react";
import { api, loadSession, saveSession } from "./api.js";

const AuthContext = createContext(null);
export const useAuth = () => useContext(AuthContext);

export function AuthProvider({ children }) {
  const [session, setSession] = useState(loadSession);

  const update = useCallback((s) => {
    saveSession(s);
    setSession(s);
  }, []);

  useEffect(() => {
    const onExpired = () => update(null);
    window.addEventListener("session-expired", onExpired);
    return () => window.removeEventListener("session-expired", onExpired);
  }, [update]);

  // Refresca el estado de aprobacion desde GET /auth/me conservando el token JWT actual
  const refreshSession = useCallback(async () => {
    const current = loadSession();
    if (!current?.token) return null;

    try {
      const fresh = await api.me();
      const merged = {
        ...current,
        email: fresh.email ?? current.email,
        role: fresh.role ?? current.role,
        voterId: fresh.voterId ?? current.voterId,
        approvalStatus: fresh.approvalStatus ?? current.approvalStatus,
        rejectionReason: fresh.rejectionReason ?? null,
      };
      update(merged);
      return merged;
    } catch {
      return current;
    }
  }, [update]);

  // Al recargar la pagina, sincroniza si un administrador ya aprobo o rechazo al votante
  useEffect(() => {
    if (session?.token && session?.role === "VOTER") {
      refreshSession();
    }
  }, [session?.token, session?.role, refreshSession]);

  const login = async (credentials) => {
    const s = await api.login(credentials);
    update(s);
    return s;
  };

  const register = async (data) => {
    const s = await api.register(data);
    update(s);
    return s;
  };

  return (
    <AuthContext.Provider
      value={{
        session,
        isAdmin: session?.role === "ADMIN",
        isVoter: session?.role === "VOTER",
        approvalStatus: session?.approvalStatus ?? "APPROVED",
        rejectionReason: session?.rejectionReason ?? null,
        login,
        register,
        refreshSession,
        logout: () => update(null),
      }}
    >
      {children}
    </AuthContext.Provider>
  );
}

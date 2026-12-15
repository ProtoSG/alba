// Pure error mapping for the REST API (contract C2: errors are `{code, message}`).
export const SESSION_EXPIRED_MESSAGE = 'Tu sesión expiró. Vuelve a ingresar.';
// Fixed text: never reveals whether the email or the password failed.
export const LOGIN_FAILED_MESSAGE = 'Correo o contraseña incorrectos.';
export const NETWORK_MESSAGE = 'No pudimos conectar con el servidor. Revisa tu conexión e inténtalo de nuevo.';
export const GENERIC_MESSAGE = 'No pudimos completar la solicitud. Inténtalo de nuevo.';

export class ApiError extends Error {
  status: number;
  code: string;
  constructor(status: number, code: string, message: string) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
    this.code = code;
  }
}

const KNOWN_MESSAGES: Record<string, string> = {
  CORREO_REGISTRADO: 'Ese correo ya está registrado. Prueba ingresando.',
  CONSENTIMIENTO_REQUERIDO: 'Necesitas aceptar el consentimiento informado para hacer una evaluación.',
  RESPUESTAS_INCOMPLETAS: 'Responde las 9 preguntas antes de enviar.',
  PERFIL_NO_REGISTRADO: 'Aún no registraste tu perfil.',
};

type ErrorBody = { code?: unknown; message?: unknown } | null | undefined;

/**
 * Maps an HTTP failure to an ApiError.
 * - Any 401 on an authenticated call (or any 401 with SESION_EXPIRADA) means the session expired.
 * - A 401 on an unauthenticated call (login) is always the fixed generic credentials message.
 */
export function toApiError(status: number, body: ErrorBody, authenticated: boolean): ApiError {
  const code = typeof body?.code === 'string' ? body.code : '';
  if (status === 401 && (authenticated || code === 'SESION_EXPIRADA')) {
    return new ApiError(401, 'SESION_EXPIRADA', SESSION_EXPIRED_MESSAGE);
  }
  if (status === 401) return new ApiError(401, 'CREDENCIALES_INVALIDAS', LOGIN_FAILED_MESSAGE);
  const serverMessage = typeof body?.message === 'string' && body.message ? body.message : '';
  const message = KNOWN_MESSAGES[code] ?? (serverMessage || `${GENERIC_MESSAGE} (${status})`);
  return new ApiError(status, code || `HTTP_${status}`, message);
}

export const isSessionExpired = (e: unknown): boolean => e instanceof ApiError && e.code === 'SESION_EXPIRADA';

/** True when the stored session token is past its expiry (or unreadable). */
export function isTokenExpired(expiresAt: string | undefined, now: number = Date.now()): boolean {
  if (!expiresAt) return false;
  const t = Date.parse(expiresAt);
  return Number.isNaN(t) ? false : t <= now;
}

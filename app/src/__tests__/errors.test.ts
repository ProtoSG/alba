import { ApiError, LOGIN_FAILED_MESSAGE, SESSION_EXPIRED_MESSAGE, isTokenExpired, toApiError } from '../logic/errors';

describe('toApiError', () => {
  it('maps 401 SESION_EXPIRADA to the session expired message', () => {
    const e = toApiError(401, { code: 'SESION_EXPIRADA', message: 'x' }, true);
    expect(e).toBeInstanceOf(ApiError);
    expect(e.code).toBe('SESION_EXPIRADA');
    expect(e.message).toBe('Tu sesión expiró. Vuelve a ingresar.');
    expect(e.message).toBe(SESSION_EXPIRED_MESSAGE);
  });
  it('treats any 401 on an authenticated call as expired, whatever the body', () => {
    expect(toApiError(401, null, true).code).toBe('SESION_EXPIRADA');
    expect(toApiError(401, { code: 'OTRO' }, true).message).toBe(SESSION_EXPIRED_MESSAGE);
  });
  it('uses the same generic text for login failures regardless of the server message', () => {
    const a = toApiError(401, { code: 'CREDENCIALES_INVALIDAS', message: 'El correo no existe' }, false);
    const b = toApiError(401, { code: 'CREDENCIALES_INVALIDAS', message: 'Contraseña incorrecta' }, false);
    expect(a.message).toBe('Correo o contraseña incorrectos.');
    expect(b.message).toBe(LOGIN_FAILED_MESSAGE);
    expect(a.code).toBe('CREDENCIALES_INVALIDAS');
  });
  it('maps known codes and falls back to the server message', () => {
    expect(toApiError(409, { code: 'CORREO_REGISTRADO' }, false).message).toMatch(/ya está registrado/);
    expect(toApiError(403, { code: 'CONSENTIMIENTO_REQUERIDO' }, true).message).toMatch(/consentimiento/);
    expect(toApiError(400, { code: 'X', message: 'Dato inválido' }, true).message).toBe('Dato inválido');
    expect(toApiError(500, null, true).status).toBe(500);
  });
});

describe('isTokenExpired', () => {
  const now = Date.parse('2026-01-01T12:00:00Z');
  it('detects past and future expiry', () => {
    expect(isTokenExpired('2026-01-01T11:59:59Z', now)).toBe(true);
    expect(isTokenExpired('2026-01-01T12:30:00Z', now)).toBe(false);
  });
  it('does not expire on missing or unreadable values', () => {
    expect(isTokenExpired(undefined, now)).toBe(false);
    expect(isTokenExpired('nope', now)).toBe(false);
  });
});

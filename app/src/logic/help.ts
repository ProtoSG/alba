// RN06: Línea 113 opción 5 and SAMU 106. Used when the server sends no resources.
export type HelpResource = { name: string; phone: string; detail: string };

export const FALLBACK_RESOURCES: HelpResource[] = [
  { name: 'Línea 113, opción 5', phone: '113', detail: 'Orientación en salud mental, gratuita y las 24 horas.' },
  { name: 'SAMU', phone: '106', detail: 'Emergencias médicas: llama si estás en peligro inmediato.' },
];

export const resourcesToShow = (fromServer: HelpResource[] | undefined | null): HelpResource[] => (fromServer && fromServer.length > 0 ? fromServer : FALLBACK_RESOURCES);
export const telUrl = (phone: string) => `tel:${phone.replace(/[^\d+]/g, '')}`;

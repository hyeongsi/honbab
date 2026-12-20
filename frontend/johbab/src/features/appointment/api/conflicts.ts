export type AppointmentConflict = { appointmentId: string; startAt: string; endAt: string; food: string };
export type ConflictPage = { items: AppointmentConflict[]; nextCursor: string | null };

// The caller supplies the authenticated session in memory; credentials are never stored in a URL.
export async function fetchAppointmentConflicts(options: {
  baseUrl: string; accessToken: string; startAt: string; endAt: string;
  excludeAppointmentId?: string; cursor?: string; signal?: AbortSignal;
}): Promise<ConflictPage> {
  const query = new URLSearchParams({ startAt: options.startAt, endAt: options.endAt });
  if (options.excludeAppointmentId) query.set('excludeAppointmentId', options.excludeAppointmentId);
  if (options.cursor) query.set('cursor', options.cursor);
  const response = await fetch(options.baseUrl.replace(/\/$/, '') + '/api/v1/me/appointments/conflicts?' + query.toString(), {
    headers: { Authorization: 'Bearer ' + options.accessToken }, signal: options.signal,
  });
  if (!response.ok) throw new Error('약속 충돌 정보를 불러오지 못했습니다.');
  const body = await response.json();
  return body.data as ConflictPage;
}

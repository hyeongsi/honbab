import { ChatRequestError } from '../realtime/chatSynchronizer';
import type { ChatSession } from '../realtime/ChatSessionContext';
import { endpoint, tokenFor } from '../realtime/chatTransport';
export type AppointmentItem = { appointmentId: string; mealTerms: { startAt: string; endAt: string; food: string }; status: string; sourceType: string };
export type AppointmentPage = { items: AppointmentItem[]; nextCursor: string | null };
/** Matches GET /api/v1/me/appointments in the backend work branch. */
export async function fetchAppointments(session: ChatSession, cursor: string | null, signal: AbortSignal): Promise<AppointmentPage> {
  const token = await tokenFor(session); const url = endpoint(session.apiBaseUrl, '/api/v1/me/appointments');
  url.searchParams.set('limit', '30'); if (cursor !== null) url.searchParams.set('cursor', cursor);
  const response = await fetch(url.toString(), { headers: { Authorization: `Bearer ${token}` }, signal });
  if (!response.ok) throw new ChatRequestError(response.status);
  const envelope: unknown = await response.json();
  if (!envelope || typeof envelope !== 'object' || !('success' in envelope) || envelope.success !== true || !('data' in envelope) || !envelope.data || typeof envelope.data !== 'object' || !('items' in envelope.data) || !Array.isArray(envelope.data.items) || !('nextCursor' in envelope.data)) throw new Error('잘못된 약속 목록 응답');
  const { items, nextCursor } = envelope.data;
  if (!(nextCursor === null || (typeof nextCursor === 'string' && nextCursor.length > 0))) throw new Error('잘못된 약속 목록 커서');
  for (const item of items) {
    if (!item || typeof item !== 'object' || typeof item.appointmentId !== 'string' || !/^[1-9]\d*$/.test(item.appointmentId) || typeof item.status !== 'string' || typeof item.sourceType !== 'string' || !item.mealTerms || typeof item.mealTerms !== 'object' || typeof item.mealTerms.startAt !== 'string' || Number.isNaN(Date.parse(item.mealTerms.startAt)) || typeof item.mealTerms.endAt !== 'string' || Number.isNaN(Date.parse(item.mealTerms.endAt)) || typeof item.mealTerms.food !== 'string') throw new Error('잘못된 약속 정보');
  }
  return { items: items as AppointmentItem[], nextCursor };
}

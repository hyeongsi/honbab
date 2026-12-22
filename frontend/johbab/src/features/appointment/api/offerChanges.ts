import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import { endpoint, tokenFor } from '../../chat/realtime/chatTransport';

export type Terms = { startAt: string; endAt: string; food: string };
export type ChangeState = 'PENDING' | 'APPLIED' | 'REJECTED' | 'EXPIRED' | 'WITHDRAWN';
export type ChangeDetail = { changeId: string; appointmentId: string; state: ChangeState; baseTerms: Terms; proposedTerms: Terms; deadlineAt: string; proposer: boolean };
export type ChangeResult = { changeId: string; state: ChangeState };
export type ChangeLookup = { status: 'UNKNOWN' } | ({ status: 'CONFIRMED' } & ChangeResult);
export type OfferNotification = { id: string; kind: string; resourceId: string; createdAt: string; readAt: string | null };
export type NotificationPage = { items: OfferNotification[]; nextBefore: string | null };
const idPattern = /^[1-9]\d*$/;
const states: readonly string[] = ['PENDING', 'APPLIED', 'REJECTED', 'EXPIRED', 'WITHDRAWN'];
const object = (value: unknown): value is Record<string, unknown> => !!value && typeof value === 'object';
const id = (value: unknown): value is string => typeof value === 'string' && idPattern.test(value);
const date = (value: unknown): value is string => typeof value === 'string' && Number.isFinite(Date.parse(value));
const terms = (value: unknown): value is Terms => object(value) && date(value.startAt) && date(value.endAt) && typeof value.food === 'string';
export class OfferChangeError extends Error { constructor(public readonly status: number) { super('서버 요청에 실패했습니다.'); } }
async function request(session: ChatSession, path: string, options: { method?: 'POST'; body?: unknown; key?: string; signal?: AbortSignal } = {}): Promise<unknown> {
  const token = await tokenFor(session);
  const controller = options.method ? new AbortController() : null;
  const timeout = controller ? setTimeout(() => controller.abort(), 15000) : null;
  try {
    const response = await fetch(endpoint(session.apiBaseUrl, path).toString(), { method: options.method ?? 'GET', signal: controller?.signal ?? options.signal,
      headers: { Authorization: `Bearer ${token}`, ...(options.key ? { 'Idempotency-Key': options.key } : {}), ...(options.body ? { 'Content-Type': 'application/json' } : {}) },
      ...(options.body ? { body: JSON.stringify(options.body) } : {}) });
    if (!response.ok) throw new OfferChangeError(response.status);
    const envelope: unknown = await response.json();
    if (!object(envelope) || envelope.success !== true || !('data' in envelope)) throw new Error('잘못된 서버 응답');
    return envelope.data;
  } finally { if (timeout) clearTimeout(timeout); }
}
function validId(value: string) { if (!id(value)) throw new Error('유효하지 않은 식별자'); return value; }
function result(value: unknown): ChangeResult {
  if (!object(value) || !id(value.changeId) || typeof value.state !== 'string' || !states.includes(value.state)) throw new Error('잘못된 변경 응답');
  return value as ChangeResult;
}
export async function getOfferChange(session: ChatSession, changeId: string, signal?: AbortSignal): Promise<ChangeDetail> {
  const value = await request(session, `/api/v1/me/offer-appointment-changes/${validId(changeId)}`, { signal });
  if (!object(value) || !id(value.changeId) || value.changeId !== changeId || !id(value.appointmentId) || typeof value.state !== 'string' || !states.includes(value.state) || !terms(value.baseTerms) || !terms(value.proposedTerms) || !date(value.deadlineAt) || typeof value.proposer !== 'boolean') throw new Error('잘못된 변경 상세');
  return value as ChangeDetail;
}
export async function proposeOfferChange(session: ChatSession, appointmentId: string, proposal: Terms & { deadlineAt?: string }, key: string): Promise<ChangeResult> {
  return result(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes`, { method: 'POST', body: proposal, key }));
}
export async function respondOfferChange(session: ChatSession, appointmentId: string, changeId: string, decision: 'AGREE' | 'REJECT', key: string): Promise<ChangeResult> {
  return result(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes/${validId(changeId)}/response`, { method: 'POST', body: { decision }, key }));
}
export async function withdrawOfferChange(session: ChatSession, appointmentId: string, changeId: string, key: string): Promise<ChangeResult> {
  return result(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes/${validId(changeId)}/withdrawal`, { method: 'POST', key }));
}
function lookup(value: unknown): ChangeLookup {
  if (!object(value)) throw new Error('잘못된 결과 조회 응답');
  if (value.status === 'UNKNOWN') return { status: 'UNKNOWN' };
  if (value.status === 'CONFIRMED') return { status: 'CONFIRMED', ...result(value) };
  throw new Error('잘못된 결과 조회 응답');
}
export async function lookupOfferProposal(session: ChatSession, appointmentId: string, proposal: Terms & { deadlineAt?: string }, key: string): Promise<ChangeLookup> {
  return lookup(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes/result`, { method: 'POST', body: proposal, key }));
}
export async function lookupOfferResponse(session: ChatSession, appointmentId: string, changeId: string, decision: 'AGREE' | 'REJECT', key: string): Promise<ChangeLookup> {
  return lookup(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes/${validId(changeId)}/response/result`, { method: 'POST', body: { decision }, key }));
}
export async function lookupOfferWithdrawal(session: ChatSession, appointmentId: string, changeId: string, key: string): Promise<ChangeLookup> {
  return lookup(await request(session, `/api/v1/appointments/${validId(appointmentId)}/offer-changes/${validId(changeId)}/withdrawal/result`, { method: 'POST', key }));
}
export async function listOfferChangeNotifications(session: ChatSession, before: string | null, signal?: AbortSignal): Promise<NotificationPage> {
  const query = new URLSearchParams({ limit: '30' }); if (before) query.set('before', validId(before));
  const value = await request(session, `/api/v1/me/notifications?${query.toString()}`, { signal });
  if (!object(value) || !Array.isArray(value.items) || !(value.nextBefore === null || id(value.nextBefore))) throw new Error('잘못된 알림 목록');
  for (const item of value.items) if (!object(item) || !id(item.id) || !id(item.resourceId) || typeof item.kind !== 'string' || !date(item.createdAt) || !(item.readAt === null || date(item.readAt))) throw new Error('잘못된 알림');
  return { items: (value.items as OfferNotification[]).filter(item => item.kind.startsWith('OFFER_CHANGE_')), nextBefore: value.nextBefore as string | null };
}

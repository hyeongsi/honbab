import { ChatSendStore } from '../../chat/realtime/chatSendStore';
import { chatPendingStorage } from '../../chat/realtime/securePendingStorage';
import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import { lookupOfferProposal, lookupOfferResponse, lookupOfferWithdrawal, proposeOfferChange, respondOfferChange, withdrawOfferChange, type ChangeLookup, type ChangeResult, type Terms } from './offerChanges';

export type OfferAction =
  | { type: 'PROPOSE'; appointmentId: string; proposal: Terms & { deadlineAt?: string } }
  | { type: 'RESPOND'; appointmentId: string; changeId: string; decision: 'AGREE' | 'REJECT' }
  | { type: 'WITHDRAW'; appointmentId: string; changeId: string };
export const offerChangeStore = new ChatSendStore(chatPendingStorage);
export function offerChangeScope(session: ChatSession, type: 'proposal' | 'response', id: string): string {
  return JSON.stringify(['offer-change-v1', session.accountId, session.apiBaseUrl, type, id]);
}
export function parseOfferAction(body: string): OfferAction {
  const value: unknown = JSON.parse(body);
  if (!value || typeof value !== 'object' || !('type' in value) || !('appointmentId' in value) || typeof value.appointmentId !== 'string' || !/^[1-9]\d*$/.test(value.appointmentId)) throw new Error('변경 요청 기록이 올바르지 않습니다.');
  if (value.type === 'PROPOSE' && 'proposal' in value && value.proposal && typeof value.proposal === 'object' && 'startAt' in value.proposal && typeof value.proposal.startAt === 'string' && Number.isFinite(Date.parse(value.proposal.startAt)) && 'endAt' in value.proposal && typeof value.proposal.endAt === 'string' && Number.isFinite(Date.parse(value.proposal.endAt)) && 'food' in value.proposal && typeof value.proposal.food === 'string' && value.proposal.food.trim().length > 0 && value.proposal.food.length <= 200 && (!('deadlineAt' in value.proposal) || (typeof value.proposal.deadlineAt === 'string' && Number.isFinite(Date.parse(value.proposal.deadlineAt))))) return value as OfferAction;
  if ((value.type === 'RESPOND' || value.type === 'WITHDRAW') && 'changeId' in value && typeof value.changeId === 'string' && /^[1-9]\d*$/.test(value.changeId) && (value.type === 'WITHDRAW' || ('decision' in value && (value.decision === 'AGREE' || value.decision === 'REJECT')))) return value as OfferAction;
  throw new Error('변경 요청 기록이 올바르지 않습니다.');
}
export async function sendOfferAction(session: ChatSession, action: OfferAction, key: string): Promise<ChangeResult> {
  try {
    if (action.type === 'PROPOSE') return await proposeOfferChange(session, action.appointmentId, action.proposal, key);
    if (action.type === 'RESPOND') return await respondOfferChange(session, action.appointmentId, action.changeId, action.decision, key);
    return await withdrawOfferChange(session, action.appointmentId, action.changeId, key);
  } catch {
    // An intermediary or security error dispatch can turn an uncertain commit into a 4xx.
    // Do not let the shared chat store delete this action based on HTTP status alone.
    throw new Error('변경 요청의 처리 결과를 확인할 수 없습니다.');
  }
}
export function lookupOfferAction(session: ChatSession, action: OfferAction, key: string): Promise<ChangeLookup> {
  if (action.type === 'PROPOSE') return lookupOfferProposal(session, action.appointmentId, action.proposal, key);
  if (action.type === 'RESPOND') return lookupOfferResponse(session, action.appointmentId, action.changeId, action.decision, key);
  return lookupOfferWithdrawal(session, action.appointmentId, action.changeId, key);
}

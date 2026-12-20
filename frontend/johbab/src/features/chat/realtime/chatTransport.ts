import { Platform } from 'react-native';
import { ChatRequestError, type ChatDependencies, type ChatSnapshot, type SocketCallbacks, type SocketConnection, type SyncPage } from './chatSynchronizer';
import type { ChatSession } from './ChatSessionContext';

type NativeSocket = new (url: string, protocols?: string | string[], options?: { headers: Record<string, string> }) => WebSocket;
export function endpoint(baseUrl: string, path: string): URL {
  const base = new URL(baseUrl);
  if (!['http:', 'https:'].includes(base.protocol) || base.username || base.password || base.search || base.hash) throw new Error('유효하지 않은 서버 주소');
  return new URL(`${base.pathname.replace(/\/$/, '')}${path}`, base.origin);
}
export async function tokenFor(session: ChatSession): Promise<string> {
  const token = await session.getAccessToken();
  if (!token) throw new ChatRequestError(401);
  return token;
}
export async function sendChatMessage(session: ChatSession, appointmentId: string, body: string, key: string): Promise<void> {
  if (!/^[1-9]\d*$/.test(appointmentId) || !body.trim() || body.length > 2000 || !key || key.length > 128) throw new Error('유효하지 않은 메시지 요청');
  const token = await tokenFor(session);
  const url = endpoint(session.apiBaseUrl, `/api/v1/appointments/${appointmentId}/messages`);
  const controller = new AbortController();
  const timeout = setTimeout(() => controller.abort(), 15000);
  try {
    const response = await fetch(url.toString(), { method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'Idempotency-Key': key }, body: JSON.stringify({ body }), signal: controller.signal });
    if (!response.ok) throw new ChatRequestError(response.status);
    const value: unknown = await response.json();
    if (!value || typeof value !== 'object' || !('success' in value) || value.success !== true || !('data' in value) || !value.data || typeof value.data !== 'object' || !('messageId' in value.data) || typeof value.data.messageId !== 'string' || !/^[1-9]\d*$/.test(value.data.messageId) || !('createdAt' in value.data) || typeof value.data.createdAt !== 'string') throw new Error('전송 결과를 확인할 수 없습니다.');
  } finally { clearTimeout(timeout); }
}
/** UNKNOWN includes in-progress, missing and unavailable records; it is not proof of non-delivery. */
export async function lookupChatMessage(session: ChatSession, appointmentId: string, body: string, key: string): Promise<'confirmed' | 'unknown'> {
  if (!/^[1-9]\d*$/.test(appointmentId) || !body.trim() || body.length > 2000 || !key || key.length > 128) throw new Error('유효하지 않은 메시지 요청');
  const token = await tokenFor(session);
  const url = endpoint(session.apiBaseUrl, `/api/v1/appointments/${appointmentId}/messages/result`);
  const controller = new AbortController(); const timeout = setTimeout(() => controller.abort(), 15000);
  try {
    const response = await fetch(url.toString(), { method: 'POST', headers: { Authorization: `Bearer ${token}`, 'Content-Type': 'application/json', 'Idempotency-Key': key }, body: JSON.stringify({ body }), signal: controller.signal });
    if (!response.ok) throw new ChatRequestError(response.status);
    const value: unknown = await response.json();
    if (!value || typeof value !== 'object' || !('success' in value) || value.success !== true || !('data' in value) || !value.data || typeof value.data !== 'object' || !('status' in value.data)) throw new Error('전송 결과를 확인할 수 없습니다.');
    if (value.data.status === 'UNKNOWN') return 'unknown';
    if (value.data.status === 'CONFIRMED' && 'messageId' in value.data && typeof value.data.messageId === 'string' && /^[1-9]\d*$/.test(value.data.messageId) && 'createdAt' in value.data && typeof value.data.createdAt === 'string') return 'confirmed';
    throw new Error('전송 결과를 확인할 수 없습니다.');
  } finally { clearTimeout(timeout); }
}
export function createChatDependencies(session: ChatSession, appointmentId: string, onSnapshot: (value: ChatSnapshot) => void): ChatDependencies {
  if (!/^[1-9]\d*$/.test(appointmentId)) throw new Error('유효하지 않은 약속 ID');
  const path = `/api/v1/appointments/${appointmentId}/messages/sync`;
  return {
    async fetchPage(afterId, signal): Promise<SyncPage> {
      const token = await tokenFor(session);
      const url = endpoint(session.apiBaseUrl, path);
      url.searchParams.set('afterId', afterId); url.searchParams.set('limit', '100');
      const response = await fetch(url.toString(), { headers: { Authorization: `Bearer ${token}` }, signal });
      if (!response.ok) throw new ChatRequestError(response.status);
      const result: unknown = await response.json();
      if (!result || typeof result !== 'object' || !('success' in result) || result.success !== true || !('data' in result)) throw new Error('잘못된 서버 응답');
      return result.data as SyncPage;
    },
    async connect(callbacks: SocketCallbacks): Promise<SocketConnection | null> {
      if (Platform.OS === 'web') return null; // Browser WebSocket cannot set the required Authorization header.
      const token = await tokenFor(session);
      const url = endpoint(session.apiBaseUrl, `/ws/chat/${appointmentId}`);
      url.protocol = url.protocol === 'https:' ? 'wss:' : 'ws:';
      const socket = new (WebSocket as unknown as NativeSocket)(url.toString(), undefined, { headers: { Authorization: `Bearer ${token}` } });
      socket.onopen = () => callbacks.onOpen();
      socket.onmessage = (event) => { if (typeof event.data === 'string') callbacks.onMessage(event.data); };
      socket.onclose = (event) => callbacks.onClose(event.code);
      socket.onerror = () => socket.close();
      return { close: () => socket.close() };
    },
    onSnapshot,
    schedule: (callback, delay) => setTimeout(callback, delay),
    cancel: (timer) => clearTimeout(timer),
  };
}

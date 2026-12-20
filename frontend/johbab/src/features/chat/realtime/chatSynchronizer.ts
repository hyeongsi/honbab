export type ChatMessage = { messageId: string; senderId: string; body: string; createdAt: string };
export type SyncPage = { items: ChatMessage[]; lastMessageId: string; hasMore: boolean };
export type ChatStatus = 'connecting' | 'connected' | 'reconnecting' | 'polling' | 'restricted' | 'error' | 'stopped';
export type ChatSnapshot = { messages: ChatMessage[]; status: ChatStatus; syncing: boolean; verified: boolean };
export type SocketConnection = { close(): void };
export type SocketCallbacks = { onOpen(): void; onMessage(value: string): void; onClose(code: number): void };
export type ChatDependencies = {
  fetchPage(afterId: string, signal: AbortSignal): Promise<SyncPage>;
  connect(callbacks: SocketCallbacks): Promise<SocketConnection | null>;
  onSnapshot(snapshot: ChatSnapshot): void;
  schedule(callback: () => void, delay: number): ReturnType<typeof setTimeout>;
  cancel(timer: ReturnType<typeof setTimeout>): void;
};
export class ChatRequestError extends Error {
  readonly status: number;
  constructor(status: number) { super('채팅 요청을 완료하지 못했습니다.'); this.status = status; }
}
const isId = (value: unknown): value is string => typeof value === 'string' && /^(0|[1-9]\d*)$/.test(value);
export function compareMessageIds(left: string, right: string): number {
  if (!isId(left) || !isId(right)) throw new Error('잘못된 메시지 ID');
  return left.length !== right.length ? left.length - right.length : left === right ? 0 : left < right ? -1 : 1;
}
function validatePage(page: SyncPage, cursor: string): ChatMessage[] {
  if (!page || !Array.isArray(page.items) || !isId(page.lastMessageId) || typeof page.hasMore !== 'boolean') throw new Error('잘못된 동기화 응답');
  const unique = new Map<string, ChatMessage>();
  for (const item of page.items) {
    if (!item || !isId(item.messageId) || item.messageId === '0' || !isId(item.senderId) || typeof item.body !== 'string' || typeof item.createdAt !== 'string') throw new Error('잘못된 메시지');
    unique.set(item.messageId, item);
  }
  const sorted = [...unique.values()].sort((a, b) => compareMessageIds(a.messageId, b.messageId));
  const maximum = sorted.at(-1)?.messageId;
  if ((maximum && maximum !== page.lastMessageId) || (!maximum && page.lastMessageId !== cursor) || (page.hasMore && (!maximum || compareMessageIds(maximum, cursor) <= 0))) throw new Error('동기화 커서 오류');
  return sorted.filter((item) => compareMessageIds(item.messageId, cursor) > 0);
}
/** Messages and cursor are deliberately in-memory together; a new instance starts from zero. */
export class ChatSynchronizer {
  private active = false;
  private generation = 0;
  private connectionVersion = 0;
  private socket: SocketConnection | null = null;
  private controller: AbortController | null = null;
  private reconnectTimer: ReturnType<typeof setTimeout> | null = null;
  private syncTimer: ReturnType<typeof setTimeout> | null = null;
  private attempts = 0;
  private cursor = '0';
  private messages: ChatMessage[] = [];
  private status: ChatStatus = 'stopped';
  private mode: 'socket' | 'polling' = 'socket';
  private syncing = false;
  private verified = false;
  private dirty = false;
  private rebuild = false;
  private readonly deps: ChatDependencies;
  constructor(deps: ChatDependencies) { this.deps = deps; }
  start(): void {
    if (this.active) return;
    this.active = true; this.generation++; this.status = 'connecting'; this.emit();
    void this.open(this.generation);
  }
  stop(): void {
    this.active = false; this.generation++; this.controller?.abort(); this.controller = null;
    this.cancelTimers(); const socket = this.socket; this.socket = null; socket?.close();
    this.messages = []; this.cursor = '0'; this.syncing = false; this.verified = false; this.dirty = false; this.rebuild = false; this.status = 'stopped'; this.emit();
  }
  retry(): void { this.stop(); this.start(); }
  private emit(): void { this.deps.onSnapshot({ messages: [...this.messages], status: this.status, syncing: this.syncing, verified: this.verified }); }
  private cancelTimers(): void {
    if (this.reconnectTimer !== null) this.deps.cancel(this.reconnectTimer);
    if (this.syncTimer !== null) this.deps.cancel(this.syncTimer);
    this.reconnectTimer = null; this.syncTimer = null;
  }
  private restrict(): void {
    this.active = false; this.generation++; this.controller?.abort(); this.cancelTimers();
    const socket = this.socket; this.socket = null; socket?.close();
    this.messages = []; this.cursor = '0'; this.syncing = false; this.verified = false; this.dirty = false; this.status = 'restricted'; this.emit();
  }
  private async open(generation: number): Promise<void> {
    const version = ++this.connectionVersion;
    const isCurrentConnection = () => this.current(generation) && this.connectionVersion === version;
    try {
      const socket = await this.deps.connect({
        onOpen: () => { if (!isCurrentConnection()) return; this.attempts = 0; this.mode = 'socket'; this.status = 'connected'; this.emit(); this.requestSync(); },
        onMessage: (value) => { if (!isCurrentConnection()) return; try { if (JSON.parse(value)?.type === 'messages_changed') this.requestSync(); } catch { /* ignore malformed hints */ } },
        onClose: (code) => { if (!isCurrentConnection()) return; this.connectionVersion++; this.socket = null; if (code === 1008) this.restrict(); else { this.requestSync(); this.scheduleReconnect(generation); } },
      });
      if (!isCurrentConnection()) { socket?.close(); return; }
      this.socket = socket;
      if (!socket) { this.mode = 'polling'; this.status = 'polling'; this.emit(); this.requestSync(); }
    } catch (error) {
      if (!isCurrentConnection()) return;
      if (error instanceof ChatRequestError && [401, 403, 404].includes(error.status)) this.restrict();
      else this.scheduleReconnect(generation);
    }
  }
  private current(generation: number): boolean { return this.active && this.generation === generation; }
  private scheduleReconnect(generation: number): void {
    if (this.reconnectTimer !== null) return;
    this.status = 'reconnecting'; this.emit();
    const delay = Math.min(1000 * 2 ** Math.min(this.attempts++, 5), 30000);
    this.reconnectTimer = this.deps.schedule(() => { this.reconnectTimer = null; if (this.current(generation)) void this.open(generation); }, delay);
  }
  requestSync(): void {
    if (!this.active) return;
    this.dirty = true;
    if (!this.syncing) void this.flush(this.generation);
  }
  private async flush(generation: number): Promise<void> {
    this.syncing = true; this.emit();
    try {
      while (this.current(generation) && this.dirty) {
        this.dirty = false;
        const rebuilding = this.rebuild;
        this.rebuild = false;
        let cursor = rebuilding ? '0' : this.cursor;
        let collected: ChatMessage[] = rebuilding ? [] : this.messages;
        let more: boolean;
        do {
          this.controller = new AbortController();
          const page = await this.deps.fetchPage(cursor, this.controller.signal);
          if (!this.current(generation)) return;
          const fresh = validatePage(page, cursor);
          if (!this.verified) { this.verified = true; this.emit(); }
          if (fresh.length) {
            collected = [...collected, ...fresh]; cursor = fresh[fresh.length - 1].messageId;
            if (!rebuilding) { this.messages = collected; this.cursor = cursor; this.emit(); }
          }
          more = page.hasMore;
        } while (more && this.current(generation));
        if (rebuilding && this.current(generation)) { this.messages = collected; this.cursor = cursor; this.emit(); }
      }
      if (this.current(generation) && this.status === 'error') this.status = this.mode === 'polling' ? 'polling' : 'connected';
      if (this.current(generation) && this.mode === 'polling') this.scheduleSync(generation, 10000);
    } catch (error) {
      if (!this.current(generation)) return;
      if (error instanceof ChatRequestError && [401, 403, 404].includes(error.status)) { this.restrict(); return; }
      this.dirty = true; if (this.mode === 'polling') this.rebuild = true; this.status = 'error'; this.scheduleSync(generation, 3000);
    } finally {
      if (this.current(generation)) { this.controller = null; this.syncing = false; this.emit(); }
    }
  }
  private scheduleSync(generation: number, delay: number): void {
    if (this.syncTimer !== null) this.deps.cancel(this.syncTimer);
    this.syncTimer = this.deps.schedule(() => { this.syncTimer = null; if (this.current(generation)) { if (this.mode === 'polling') this.rebuild = true; this.requestSync(); } }, delay);
  }
}

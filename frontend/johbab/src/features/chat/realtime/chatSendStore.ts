import type { PendingStorage } from './pendingStorage';
export type SendPhase = 'sending' | 'uncertain' | 'rejected' | 'sent';
export type SendSnapshot = { phase: SendPhase; body: string } | null;
type Entry = { phase: SendPhase; body: string; key: string; uncertain: boolean; account: string };
type SendFn = (body: string, key: string) => Promise<void>;
export class ChatSendStore {
  private entries = new Map<string, Entry>();
  private listeners = new Map<string, Set<(value: SendSnapshot) => void>>();
  private hydrated = new Map<string, string>();
  private loading = new Map<string, Promise<void>>();
  private flights = new Map<string, Promise<void>>();
  private epochs = new Map<string, number>();
  private readonly storage: PendingStorage;
  constructor(storage: PendingStorage) { this.storage = storage; }
  snapshot(scope: string): SendSnapshot { const e = this.entries.get(scope); return e ? { phase: e.phase, body: e.body } : null; }
  subscribe(scope: string, listener: (value: SendSnapshot) => void): () => void {
    let group = this.listeners.get(scope); if (!group) { group = new Set(); this.listeners.set(scope, group); }
    group.add(listener); listener(this.snapshot(scope));
    return () => { group.delete(listener); if (!group.size) this.listeners.delete(scope); };
  }
  private emit(scope: string): void { for (const listener of this.listeners.get(scope) ?? []) listener(this.snapshot(scope)); }
  clearAccount(account: string): void {
    this.epochs.set(account, (this.epochs.get(account) ?? 0) + 1);
    for (const [scope, entry] of this.entries) if (entry.account === account) { this.entries.delete(scope); this.emit(scope); }
    for (const [scope, owner] of this.hydrated) if (owner === account) this.hydrated.delete(scope);
  }
  acknowledge(scope: string): void { if (this.entries.get(scope)?.phase === 'sent') { this.entries.delete(scope); this.emit(scope); } }
  async restore(scope: string, account: string): Promise<void> {
    const initialEpoch = this.epochs.get(account) ?? 0;
    const flight = this.flights.get(scope); if (flight) await flight;
    if ((this.epochs.get(account) ?? 0) !== initialEpoch) throw new Error('세션이 변경되었습니다.');
    if (this.hydrated.get(scope) === account) return;
    let task = this.loading.get(scope);
    if (!task) {
      const epoch = this.epochs.get(account) ?? 0;
      task = (async () => {
        const pending = await this.storage.load(scope);
        if ((this.epochs.get(account) ?? 0) !== epoch) return;
        if (pending && !this.entries.has(scope)) this.entries.set(scope, { ...pending, phase: 'uncertain', uncertain: true, account });
        this.hydrated.set(scope, account); this.emit(scope);
      })();
      this.loading.set(scope, task);
    }
    try { await task; } finally { if (this.loading.get(scope) === task) this.loading.delete(scope); }
    if ((this.epochs.get(account) ?? 0) !== initialEpoch) throw new Error('세션이 변경되었습니다.');
    if (this.hydrated.get(scope) !== account) await this.restore(scope, account);
  }
  async send(scope: string, account: string, body: string, createKey: () => string, send: SendFn): Promise<void> {
    if (!body.trim() || body.length > 2000) throw new Error('메시지 길이를 확인해 주세요.');
    if (this.flights.has(scope) || this.entries.get(scope)?.phase === 'sending') return;
    const epoch = this.epochs.get(account) ?? 0;
    await this.restore(scope, account);
    if ((this.epochs.get(account) ?? 0) !== epoch) throw new Error('세션이 변경되었습니다.');
    if (this.flights.has(scope)) return;
    let entry = this.entries.get(scope);
    if (entry?.phase === 'sending') return;
    if (entry?.phase === 'uncertain' && entry.body !== body) throw new Error('이전 전송 결과를 먼저 확인해 주세요.');
    const fresh = !entry || entry.phase === 'rejected' || entry.phase === 'sent';
    if (fresh) { entry = { phase: 'sending', body, key: createKey(), uncertain: false, account }; this.entries.set(scope, entry); }
    else entry!.phase = 'sending';
    const current = entry!; this.emit(scope);
    const task = this.execute(scope, current, fresh, send);
    this.flights.set(scope, task);
    try { await task; } finally { if (this.flights.get(scope) === task) this.flights.delete(scope); }
  }
  async checkResult(scope: string, account: string, check: (body: string, key: string) => Promise<'confirmed' | 'unknown'>): Promise<'confirmed' | 'unknown'> {
    await this.restore(scope, account);
    const entry = this.entries.get(scope);
    if (!entry || entry.account !== account || entry.phase !== 'uncertain' || this.flights.has(scope)) throw new Error('확인할 미확정 전송이 없습니다.');
    entry.phase = 'sending'; this.emit(scope);
    let result: 'confirmed' | 'unknown' = 'unknown';
    const task = (async () => {
      try {
        result = await check(entry.body, entry.key);
        if (result === 'confirmed') {
          await this.storage.complete(scope);
          if (this.entries.get(scope) === entry) { entry.phase = 'sent'; this.emit(scope); }
        }
      } finally {
        if (this.entries.get(scope) === entry && entry.phase === 'sending') { entry.phase = 'uncertain'; this.emit(scope); }
      }
    })();
    this.flights.set(scope, task);
    try { await task; return result; } finally { if (this.flights.get(scope) === task) this.flights.delete(scope); }
  }
  private async execute(scope: string, entry: Entry, fresh: boolean, send: SendFn): Promise<void> {
    if (fresh) {
      try { await this.storage.save(scope, { body: entry.body, key: entry.key }); }
      catch (error) { if (this.entries.get(scope) === entry) { this.entries.delete(scope); this.hydrated.delete(scope); this.emit(scope); } throw error; }
    }
    if (this.entries.get(scope) !== entry) return;
    try {
      await send(entry.body, entry.key);
    } catch (error) {
      const status = typeof error === 'object' && error !== null && 'status' in error && typeof error.status === 'number' ? error.status : 0;
      const rejected = !entry.uncertain && status >= 400 && status < 500 && status !== 408 && status !== 429;
      if (rejected) {
        try { await this.storage.complete(scope); }
        catch { entry.uncertain = true; if (this.entries.get(scope) === entry) { entry.phase = 'uncertain'; this.emit(scope); } return; }
      } else entry.uncertain = true;
      if (this.entries.get(scope) === entry) { entry.phase = rejected ? 'rejected' : 'uncertain'; this.emit(scope); }
      return;
    }
    try { await this.storage.complete(scope); }
    catch { entry.uncertain = true; if (this.entries.get(scope) === entry) { entry.phase = 'uncertain'; this.emit(scope); } return; }
    if (this.entries.get(scope) === entry) { entry.phase = 'sent'; this.emit(scope); }
  }
}

export function chatSendScope(account: string, baseUrl: string, appointmentId: string): string { return JSON.stringify([account, baseUrl, appointmentId]); }

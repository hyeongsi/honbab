export type PendingMessage = { key: string; body: string };
export type PendingStorage = { load(scope: string): Promise<PendingMessage | null>; save(scope: string, value: PendingMessage): Promise<void>; complete(scope: string): Promise<void> };
export type SecureKeyValue = { get(key: string): Promise<string | null>; set(key: string, value: string): Promise<void>; remove(key: string): Promise<void> };
type Manifest = { version: 1; state: 'preparing' | 'ready' | 'completed'; generation: string; count: number };
/** Small independently encrypted chunks. Never send until the ready manifest is stored. */
export class ChunkedPendingStorage implements PendingStorage {
  private readonly kv: SecureKeyValue;
  private readonly scopeKey: (scope: string) => Promise<string>;
  private readonly newGeneration: () => string;
  constructor(kv: SecureKeyValue, scopeKey: (scope: string) => Promise<string>, newGeneration: () => string) { this.kv = kv; this.scopeKey = scopeKey; this.newGeneration = newGeneration; }
  private async names(scope: string) { const hash = await this.scopeKey(scope); if (!/^[a-f0-9]{64}$/.test(hash)) throw new Error('보안 저장소 식별자 오류'); return `chat_pending_${hash}`; }
  private parseManifest(raw: string): Manifest {
    const value: unknown = JSON.parse(raw);
    if (!value || typeof value !== 'object' || !('version' in value) || value.version !== 1 || !('state' in value) || typeof value.state !== 'string' || !['preparing', 'ready', 'completed'].includes(value.state) || !('generation' in value) || typeof value.generation !== 'string' || !/^[a-zA-Z0-9-]{1,64}$/.test(value.generation) || !('count' in value) || !Number.isInteger(value.count) || (value.count as number) < 1 || (value.count as number) > 32) throw new Error('미확정 전송 기록을 확인할 수 없습니다.');
    return value as Manifest;
  }
  private chunkName(base: string, manifest: Manifest, index: number): string { return `${base}_${manifest.generation}_${index}`; }
  private async cleanup(base: string, manifest: Manifest): Promise<void> {
    for (let i = 0; i < manifest.count; i++) await this.kv.remove(this.chunkName(base, manifest, i));
    await this.kv.remove(base);
  }
  async load(scope: string): Promise<PendingMessage | null> {
    const base = await this.names(scope); const raw = await this.kv.get(base); if (raw === null) return null;
    const manifest = this.parseManifest(raw);
    if (manifest.state !== 'ready') { await this.cleanup(base, manifest); return null; }
    let payload = '';
    for (let i = 0; i < manifest.count; i++) { const chunk = await this.kv.get(this.chunkName(base, manifest, i)); if (chunk === null) throw new Error('미확정 전송 기록 일부가 없습니다.'); payload += chunk; }
    const value: unknown = JSON.parse(payload);
    if (!value || typeof value !== 'object' || !('key' in value) || typeof value.key !== 'string' || !value.key || value.key.length > 128 || !('body' in value) || typeof value.body !== 'string' || !value.body.trim() || value.body.length > 2000) throw new Error('미확정 전송 기록이 올바르지 않습니다.');
    return { key: value.key, body: value.body };
  }
  async save(scope: string, value: PendingMessage): Promise<void> {
    const base = await this.names(scope); if (await this.kv.get(base) !== null) throw new Error('먼저 기존 전송을 확인해 주세요.');
    const characters = Array.from(JSON.stringify(value)); const chunks: string[] = [];
    for (let i = 0; i < characters.length; i += 256) chunks.push(characters.slice(i, i + 256).join(''));
    const manifest: Manifest = { version: 1, state: 'preparing', generation: this.newGeneration(), count: chunks.length };
    if (!/^[a-zA-Z0-9-]{1,64}$/.test(manifest.generation) || manifest.count < 1 || manifest.count > 32) throw new Error('전송 기록 생성 오류');
    await this.kv.set(base, JSON.stringify(manifest));
    for (let i = 0; i < chunks.length; i++) await this.kv.set(this.chunkName(base, manifest, i), chunks[i]);
    manifest.state = 'ready'; await this.kv.set(base, JSON.stringify(manifest));
  }
  async complete(scope: string): Promise<void> {
    const base = await this.names(scope); const raw = await this.kv.get(base); if (raw === null) throw new Error('미확정 전송 기록이 없습니다.');
    const manifest = this.parseManifest(raw); if (manifest.state !== 'ready' && manifest.state !== 'completed') throw new Error('전송 기록 상태 오류');
    if (manifest.state === 'ready') { manifest.state = 'completed'; await this.kv.set(base, JSON.stringify(manifest)); }
    await this.cleanup(base, manifest);
  }
}

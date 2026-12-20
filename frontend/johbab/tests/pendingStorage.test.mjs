import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { ChunkedPendingStorage } from '../src/features/chat/realtime/pendingStorage.ts';
import { ChatSendStore, chatSendScope } from '../src/features/chat/realtime/chatSendStore.ts';
const tick=()=>new Promise(r=>setImmediate(r));
class MemoryKv {
 constructor(){this.data=new Map();this.failSet=null;this.failRemove=null;}
 async get(k){return this.data.get(k)??null;}
 async set(k,v){if(this.failSet?.(k,v))throw Error('storage failure');this.data.set(k,v);}
 async remove(k){if(this.failRemove?.(k))throw Error('storage failure');this.data.delete(k);}
}
function create(kv){return new ChunkedPendingStorage(kv,async scope=>(scope==='one'?'a':scope==='two'?'b':'c').repeat(64),()=> 'test-generation');}
describe('종료 후 미확정 전송 복구',()=>{
 it('긴 유니코드 본문과 키를 작은 항목에 저장하고 같은 범위만 읽는다',async()=>{
  const kv=new MemoryKv(),storage=create(kv),body='😀한'.repeat(600);await storage.save('one',{key:'id-key',body});
  assert.deepEqual(await storage.load('one'),{key:'id-key',body});assert.equal(await storage.load('two'),null);
  for(const value of kv.data.values())assert.ok(Buffer.byteLength(value,'utf8')<2048);
  await storage.complete('one');assert.equal(await storage.load('one'),null);assert.equal(kv.data.size,0);
 });
 it('저장이 준비 단계에서 중단되면 네트워크 전송 없이 복구 시 정리한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv);let called=0;kv.failSet=(key)=>key.endsWith('_0');const store=new ChatSendStore(storage);
  await assert.rejects(()=>store.send('one','account','본문',()=> 'key',async()=>{called++;}));assert.equal(called,0);
  kv.failSet=null;assert.equal(await storage.load('one'),null);assert.equal(kv.data.size,0);
 });
 it('ready 기록의 일부가 손상되면 기록을 지우거나 새 전송하지 않는다',async()=>{
  const kv=new MemoryKv(),storage=create(kv);await storage.save('one',{key:'key',body:'본문'});kv.data.delete([...kv.data.keys()].find(k=>k.endsWith('_0')));
  const store=new ChatSendStore(storage);let called=0;await assert.rejects(()=>store.restore('one','account'));
  await assert.rejects(()=>store.send('one','account','새 본문',()=> 'other',async()=>{called++;}));assert.equal(called,0);assert.ok(kv.data.size>0);
 });
 it('앱 재시작 후 자동 발송하지 않고 원래 키·본문으로만 재시도한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv),scope=chatSendScope('7','https://example.test','15');const original=new ChatSendStore(storage);
  await original.send(scope,'7','안녕',()=> 'original-key',async()=>{throw Error('응답 유실');});
  const restarted=new ChatSendStore(storage);let calls=0;await restarted.restore(scope,'7');assert.deepEqual(restarted.snapshot(scope),{phase:'uncertain',body:'안녕'});assert.equal(calls,0);
  await assert.rejects(()=>restarted.send(scope,'7','다른 내용',()=> 'new-key',async()=>{}));
  await restarted.send(scope,'7','안녕',()=> 'new-key',async(body,key)=>{calls++;assert.equal(body,'안녕');assert.equal(key,'original-key');});
  assert.equal(calls,1);assert.equal(restarted.snapshot(scope).phase,'sent');assert.equal(await storage.load(scope),null);
 });
 it('성공 기록 뒤 정리가 중단되어도 다시 발송하지 않는다',async()=>{
  const kv=new MemoryKv(),storage=create(kv);await storage.save('one',{key:'key',body:'본문'});let failed=false;
  kv.failRemove=()=>{if(!failed){failed=true;return true;}return false;};await assert.rejects(()=>storage.complete('one'));
  kv.failRemove=null;assert.equal(await storage.load('one'),null);assert.equal(kv.data.size,0);
 });
 it('저장 중 로그아웃하면 서버에 보내지 않고 다음 로그인에 남긴다',async()=>{
  let resolve;let persisted=null,started;const saving=new Promise(r=>{started=r;});
  const storage={load:async()=>persisted,save:async(_scope,value)=>{started();await new Promise(r=>{resolve=r;});persisted=value;},complete:async()=>{persisted=null;}};
  const scope=chatSendScope('7','https://example.test','15'),store=new ChatSendStore(storage);let calls=0;
  const send=store.send(scope,'7','안녕',()=> 'key',async()=>{calls++;});await saving;store.clearAccount('7');resolve();await send;assert.equal(calls,0);
  const restarted=new ChatSendStore(storage);await restarted.restore(scope,'7');assert.equal(restarted.snapshot(scope).phase,'uncertain');
 });
 it('보안 저장을 사용할 수 없으면 요청 자체를 보내지 않는다',async()=>{
  const storage={load:async()=>{throw Error('unsupported');},save:async()=>{},complete:async()=>{}};const store=new ChatSendStore(storage);let calls=0;
  await assert.rejects(()=>store.send('one','7','안녕',()=> 'key',async()=>{calls++;}));await tick();assert.equal(calls,0);
 });
 it('요청 진행 중 추가 클릭은 성공 후 새 키의 중복 요청을 만들지 않는다',async()=>{
  const kv=new MemoryKv(),storage=create(kv),store=new ChatSendStore(storage);let resolve,started,calls=0;const began=new Promise(r=>{started=r;});
  const first=store.send('one','7','안녕',()=> 'key',()=>{calls++;started();return new Promise(r=>{resolve=r;});});await began;
  await store.send('one','7','안녕',()=> 'second-key',async()=>{calls++;});assert.equal(calls,1);resolve();await first;assert.equal(calls,1);assert.equal(store.snapshot('one').phase,'sent');
 });
 it('기록 완료 후 전송 전에 종료돼도 동일 키로 복구한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv);await storage.save('one',{key:'before-send',body:'저장된 본문'});
  const restarted=new ChatSendStore(storage);await restarted.restore('one','7');assert.deepEqual(restarted.snapshot('one'),{phase:'uncertain',body:'저장된 본문'});
  let used;await restarted.send('one','7','저장된 본문',()=> 'new',async(_body,key)=>{used=key;});assert.equal(used,'before-send');
 });
 it('서버 성공 후 저장소 정리가 실패해도 동일 키를 유지한다',async()=>{
  let record=null,fail=true;const storage={load:async()=>record,save:async(_scope,v)=>{record=v;},complete:async()=>{if(fail)throw Error('storage unavailable');record=null;}};
  const first=new ChatSendStore(storage);await first.send('one','7','본문',()=> 'original',async()=>{});assert.equal(first.snapshot('one').phase,'uncertain');
  const next=new ChatSendStore(storage);await next.restore('one','7');fail=false;let used;await next.send('one','7','본문',()=> 'new',async(_body,key)=>{used=key;});assert.equal(used,'original');assert.equal(record,null);
 });
 it('복구 중 로그아웃하면 저장된 본문을 메모리에 표시하지 않는다',async()=>{
  let resolve,started;const began=new Promise(r=>{started=r;});const storage={load:async()=>{started();return await new Promise(r=>{resolve=r;});},save:async()=>{},complete:async()=>{}};
  const store=new ChatSendStore(storage);const loading=store.restore('one','7');await began;store.clearAccount('7');resolve({key:'key',body:'비공개'});
  await assert.rejects(()=>loading);assert.equal(store.snapshot('one'),null);
 });
 it('잘못된 상태 형식은 기록을 삭제하지 않고 복구를 중단한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv);await storage.save('one',{key:'key',body:'본문'});
  const base='chat_pending_'+ 'a'.repeat(64), manifest=JSON.parse(kv.data.get(base));manifest.state=['ready'];kv.data.set(base,JSON.stringify(manifest));
  await assert.rejects(()=>storage.load('one'));assert.ok(kv.data.has(base));assert.ok(kv.data.size>1);
 });
 it('서버 결과 미확인과 조회 실패는 키와 메시지를 보존한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv),store=new ChatSendStore(storage);await store.send('one','7','본문',()=> 'original',async()=>{throw Error('응답 유실');});
  assert.equal(await store.checkResult('one','7',async(b,k)=>{assert.equal(b,'본문');assert.equal(k,'original');return 'unknown';}),'unknown');
  assert.equal(store.snapshot('one').phase,'uncertain');await assert.rejects(()=>store.checkResult('one','7',async()=>{throw Error('서버 오류');}));assert.equal(store.snapshot('one').phase,'uncertain');assert.equal((await storage.load('one')).key,'original');
 });
 it('서버에서 확정 확인 후에만 로컬 기록을 정리한다',async()=>{
  const kv=new MemoryKv(),storage=create(kv),store=new ChatSendStore(storage);await store.send('one','7','본문',()=> 'original',async()=>{throw Error('응답 유실');});
  assert.equal(await store.checkResult('one','7',async()=> 'confirmed'),'confirmed');assert.equal(store.snapshot('one').phase,'sent');assert.equal(await storage.load('one'),null);
 });
});

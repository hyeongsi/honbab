import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { ChatSendStore, chatSendScope } from '../src/features/chat/realtime/chatSendStore.ts';
import { ChatRequestError } from '../src/features/chat/realtime/chatSynchronizer.ts';
function memoryStorage() {
 const data=new Map();return {load:async k=>data.get(k)??null,save:async(k,v)=>{if(data.has(k))throw Error('exists');data.set(k,{...v});},complete:async k=>{if(!data.has(k))throw Error('missing');data.delete(k);}};
}
function newStore(){return new ChatSendStore(memoryStorage());}
describe('채팅 전송',()=>{
 it('응답 불명확 후 같은 본문과 멱등 키로 재시도한다',async()=>{
  const store=newStore(), calls=[];const scope=chatSendScope('1','https://example.test','2');let n=0,keys=0;
  const send=async(body,key)=>{calls.push({body,key});if(++n===1)throw new Error('연결 끊김');};
  await store.send(scope,'1','안녕',()=>`key-${++keys}`,send);assert.equal(store.snapshot(scope).phase,'uncertain');
  await assert.rejects(()=>store.send(scope,'1','다른 글',()=>`key-${++keys}`,send));
  await store.send(scope,'1','안녕',()=>`key-${++keys}`,send);assert.equal(store.snapshot(scope).phase,'sent');assert.deepEqual(calls,[{body:'안녕',key:'key-1'},{body:'안녕',key:'key-1'}]);assert.equal(keys,1);
  store.acknowledge(scope);assert.equal(store.snapshot(scope),null);
 });
 it('이전 결과가 불명확하면 이후 403도 원본 요청을 유지한다',async()=>{
  const store=newStore();await store.send('room','1','hello',()=> 'key',async()=>{throw Error('timeout');});
  await store.send('room','1','hello',()=> 'other',async()=>{throw new ChatRequestError(403);});assert.equal(store.snapshot('room').phase,'uncertain');
 });
 it('확인된 최초 거절은 입력 변경을 허용하며 새 키를 만든다',async()=>{
  const store=newStore();await store.send('room','1','hello',()=> 'key1',async()=>{throw new ChatRequestError(403);});assert.equal(store.snapshot('room').phase,'rejected');
  let key;await store.send('room','1','new',()=> 'key2',async(_,k)=>{key=k;});assert.equal(key,'key2');assert.equal(store.snapshot('room').phase,'sent');
 });
 it('중복 버튼과 진행 중 로그아웃은 중복 전송·상태 복원을 막는다',async()=>{
  const store=newStore();let resolve,calls=0;const first=store.send('room','1','hello',()=> 'key',()=>{calls++;return new Promise(r=>{resolve=r;});});
  await store.send('room','1','hello',()=> 'other',async()=>{calls++;});assert.equal(calls,1);store.clearAccount('1');resolve();await first;assert.equal(store.snapshot('room'),null);
 });
 it('잘못된 메시지를 보내지 않는다',async()=>{
  const store=newStore();await assert.rejects(()=>store.send('room','1','  ',()=> 'key',async()=>{}));await assert.rejects(()=>store.send('room','1','x'.repeat(2001),()=> 'key',async()=>{}));assert.equal(store.snapshot('room'),null);
 });
 it('화면 재진입 시 동일 약속의 미확정 전송을 복구하고 다른 약속에는 노출하지 않는다',async()=>{
  const store=newStore();const a=chatSendScope('1','https://example.test','10'),b=chatSendScope('1','https://example.test','11');
  await store.send(a,'1','민감한 내용',()=> 'key',async()=>{throw Error('timeout');});let restored;const stop=store.subscribe(a,value=>{restored=value;});assert.deepEqual(restored,{phase:'uncertain',body:'민감한 내용'});assert.equal(store.snapshot(b),null);stop();store.clearAccount('1');assert.equal(store.snapshot(a),null);
 });
});

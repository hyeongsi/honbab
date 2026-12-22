import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import typescript from 'typescript';
import { ChatSendStore } from '../src/features/chat/realtime/chatSendStore.ts';
import { ChunkedPendingStorage } from '../src/features/chat/realtime/pendingStorage.ts';
const options={compilerOptions:{module:typescript.ModuleKind.CommonJS,target:typescript.ScriptTarget.ES2022}};
const transpile=async path=>typescript.transpileModule(await readFile(new URL(path,import.meta.url),'utf8'),options).outputText;
const apiCode=await transpile('../src/features/appointment/api/offerChanges.ts');
const actionCode=await transpile('../src/features/appointment/api/offerChangeActions.ts');
function load(fetch,storage={load:async()=>null,save:async()=>{},complete:async()=>{}}){
 const api={exports:{}};
 const transport={endpoint:(base,path)=>new URL(path,base),tokenFor:async session=>session.getAccessToken()};
 new Function('require','module','exports','fetch',apiCode)(()=>transport,api,api.exports,fetch);
 const actions={exports:{}};new Function('require','module','exports',actionCode)(name=>name.includes('chatSendStore')?{ChatSendStore}:name.includes('securePendingStorage')?{chatPendingStorage:storage}:api.exports,actions,actions.exports);
 return {...api.exports,...actions.exports};
}
const session={accountId:'3',apiBaseUrl:'https://example.test',getAccessToken:async()=> 'token'};
const terms={startAt:'2027-01-01T10:00:00Z',endAt:'2027-01-01T11:00:00Z',food:'한식'};
const detail={changeId:'7',appointmentId:'9',state:'PENDING',baseTerms:terms,proposedTerms:terms,deadlineAt:'2027-01-01T09:00:00Z',proposer:false};
const ok=data=>({ok:true,json:async()=>({success:true,data})});
describe('직접 제안 약속 변경 API',()=>{
 it('제안·응답·철회의 경로와 본문, 인증과 멱등 키를 전달한다',async()=>{
  const calls=[];const api=load(async(url,options)=>{calls.push({url,options});return ok({changeId:'7',state:'PENDING'});});
  await api.proposeOfferChange(session,'9',terms,'key-1');await api.respondOfferChange(session,'9','7','AGREE','key-2');await api.withdrawOfferChange(session,'9','7','key-3');
  assert.equal(calls[0].url,'https://example.test/api/v1/appointments/9/offer-changes');assert.deepEqual(JSON.parse(calls[0].options.body),terms);
  assert.equal(calls[0].options.headers.Authorization,'Bearer token');assert.equal(calls[0].options.headers['Idempotency-Key'],'key-1');
  assert.equal(calls[1].url,'https://example.test/api/v1/appointments/9/offer-changes/7/response');assert.deepEqual(JSON.parse(calls[1].options.body),{decision:'AGREE'});
  assert.equal(calls[2].url,'https://example.test/api/v1/appointments/9/offer-changes/7/withdrawal');
 });
 it('알림 식별자로 상세를 확인하고 다른 식별자나 손상된 응답을 거부한다',async()=>{
  const api=load(async()=>ok(detail));assert.deepEqual(await api.getOfferChange(session,'7'),detail);
  await assert.rejects(()=>api.getOfferChange(session,'8'));await assert.rejects(()=>api.getOfferChange(session,'../7'));
  const bad=load(async()=>ok({...detail,proposer:'false'}));await assert.rejects(()=>bad.getOfferChange(session,'7'));
 });
 it('알림은 다른 종류를 제외하되 다음 페이지 커서를 유지한다',async()=>{
  let url;const api=load(async path=>{url=path;return ok({items:[{id:'1',kind:'CHANGE_RESULT',resourceId:'4',createdAt:terms.startAt,readAt:null},{id:'2',kind:'OFFER_CHANGE_PROPOSED',resourceId:'7',createdAt:terms.startAt,readAt:null}],nextBefore:'1'});});
  const page=await api.listOfferChangeNotifications(session,'4');assert.match(url,/before=4/);assert.equal(page.items.length,1);assert.equal(page.items[0].resourceId,'7');assert.equal(page.nextBefore,'1');
 });
 it('앱 재시작 후 기록을 복구하고 UNKNOWN은 보존하며 확인된 결과만 지운다',async()=>{
  const kv=new Map();const storage=new ChunkedPendingStorage({get:async k=>kv.get(k)??null,set:async(k,v)=>kv.set(k,v),remove:async k=>kv.delete(k)},async()=> 'a'.repeat(64),()=> 'generation');
  const api=load(async()=>ok(detail),storage);const scope=api.offerChangeScope(session,'proposal','9');const body=JSON.stringify({type:'PROPOSE',appointmentId:'9',proposal:terms});
  await api.offerChangeStore.send(scope,'3',body,()=> 'uuid',async()=>{throw new Error('offline');});
  const restarted=load(async()=>ok(detail),storage).offerChangeStore;await restarted.restore(scope,'3');assert.equal(restarted.snapshot(scope).phase,'uncertain');assert.equal(restarted.snapshot(scope).body,body);
  assert.equal(await restarted.checkResult(scope,'3',async()=> 'unknown'),'unknown');assert.ok(await storage.load(scope));
  let usedKey;await restarted.send(scope,'3',body,()=> 'new',async(_,key)=>{usedKey=key;});assert.equal(usedKey,'uuid');assert.equal(await storage.load(scope),null);
 });
 it('보안 저장이 실패하면 네트워크를 호출하지 않는다',async()=>{
  const api=load(async()=>ok(detail),{load:async()=>null,save:async()=>{throw new Error('unavailable');},complete:async()=>{}});let sent=false;
  await assert.rejects(()=>api.offerChangeStore.send('scope','3','body',()=> 'key',async()=>{sent=true;}));assert.equal(sent,false);
 });
 it('조건 변경 응답이 인증 오류로 변환되어도 미확정 기록을 보존한다',async()=>{
  const kv=new Map();const storage=new ChunkedPendingStorage({get:async k=>kv.get(k)??null,set:async(k,v)=>kv.set(k,v),remove:async k=>kv.delete(k)},async()=> 'b'.repeat(64),()=> 'generation');
  const api=load(async()=>({ok:false,status:401}),storage);const action={type:'PROPOSE',appointmentId:'9',proposal:terms};
  await api.offerChangeStore.send('scope','3',JSON.stringify(action),()=> 'key',async(body,key)=>{await api.sendOfferAction(session,api.parseOfferAction(body),key);});
  assert.equal(api.offerChangeStore.snapshot('scope').phase,'uncertain');assert.equal((await storage.load('scope')).key,'key');
 });
 it('계정·서버·요청 종류·약속별 복구 범위를 구분한다',()=>{
  const api=load(async()=>ok(detail));const base=api.offerChangeScope(session,'proposal','9');
  assert.notEqual(base,api.offerChangeScope({...session,accountId:'4'},'proposal','9'));
  assert.notEqual(base,api.offerChangeScope({...session,apiBaseUrl:'https://other.test'},'proposal','9'));
  assert.notEqual(base,api.offerChangeScope(session,'response','9'));
  assert.notEqual(base,api.offerChangeScope(session,'proposal','10'));
  assert.throws(()=>api.parseOfferAction('{"type":"RESPOND","appointmentId":"9","changeId":"7","decision":"OTHER"}'));
 });
});

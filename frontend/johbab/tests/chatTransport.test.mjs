import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import typescript from 'typescript';
import * as sync from '../src/features/chat/realtime/chatSynchronizer.ts';
const source = await readFile(new URL('../src/features/chat/realtime/chatTransport.ts', import.meta.url), 'utf8');
const code = typescript.transpileModule(source, { compilerOptions: { module: typescript.ModuleKind.CommonJS, target: typescript.ScriptTarget.ES2022 } }).outputText;
function load(platform, fakeFetch, Socket) {
 const module={exports:{}};
 const require=(name)=>name==='react-native'?{Platform:{OS:platform}}:name==='./chatSynchronizer'?sync:(()=>{throw Error(`unexpected import ${name}`)})();
 new Function('require','module','exports','fetch','WebSocket',code)(require,module,module.exports,fakeFetch,Socket);
 return module.exports;
}
const session={accountId:'7',apiBaseUrl:'https://example.test/proxy',getAccessToken:async()=> 'test-secret'};
describe('채팅 전송 계층',()=>{
 it('REST 동기화 경로와 Bearer 헤더를 사용하고 웹은 WebSocket 대신 폴링한다',async()=>{
  let received;const create=load('web',async(url,options)=>{received={url,options};return {ok:true,json:async()=>({success:true,data:{items:[],lastMessageId:'42',hasMore:false}})};},null).createChatDependencies;
  const deps=create(session,'123',()=>{});const data=await deps.fetchPage('42',new AbortController().signal);
  assert.equal(received.url,'https://example.test/proxy/api/v1/appointments/123/messages/sync?afterId=42&limit=100');assert.equal(received.options.headers.Authorization,'Bearer test-secret');assert.equal(data.lastMessageId,'42');
  assert.equal(await deps.connect({onOpen(){},onMessage(){},onClose(){}}),null);
 });
 it('네이티브 WebSocket에 인증 헤더를 넣고 URL에는 토큰을 넣지 않는다',async()=>{
  let socket;class NativeSocket{constructor(url,protocols,options){this.url=url;this.options=options;socket=this;}close(){this.closed=true;}}
  const deps=load('ios',null,NativeSocket).createChatDependencies(session,'123',()=>{});let opened=false,hint='',closed=0;
  const connection=await deps.connect({onOpen(){opened=true;},onMessage(v){hint=v;},onClose(code){closed=code;}});
  assert.equal(socket.url,'wss://example.test/proxy/ws/chat/123');assert.equal(socket.options.headers.Authorization,'Bearer test-secret');assert.ok(!socket.url.includes('test-secret'));
  socket.onopen();socket.onmessage({data:'{"type":"messages_changed"}'});socket.onclose({code:1008});assert.equal(opened,true);assert.ok(hint.includes('messages_changed'));assert.equal(closed,1008);connection.close();assert.equal(socket.closed,true);
 });
 it('잘못된 약속 ID와 서버 주소, 접근 거부를 처리한다',async()=>{
  const create=load('web',async()=>({ok:false,status:403}),null).createChatDependencies;assert.throws(()=>create(session,'review',()=>{}));
  const bad=create({...session,apiBaseUrl:'https://user:pass@example.test'},'1',()=>{});await assert.rejects(()=>bad.fetchPage('0',new AbortController().signal));
  const deps=create(session,'1',()=>{});await assert.rejects(()=>deps.fetchPage('0',new AbortController().signal),{status:403});
 });
 it('전송 계층과 동기화 엔진이 실시간 신호 후 새 메시지를 반영한다',async()=>{
  let socket;class NativeSocket{constructor(){socket=this;}close(){}}
  let messages=[{messageId:'1',senderId:'7',body:'처음',createdAt:'2026-12-19T00:00:00Z'}];
  const fakeFetch=async url=>{const after=new URL(url).searchParams.get('afterId');const items=messages.filter(m=>sync.compareMessageIds(m.messageId,after)>0);return {ok:true,json:async()=>({success:true,data:{items,lastMessageId:items.at(-1)?.messageId??after,hasMore:false}})};};
  let state;const deps=load('android',fakeFetch,NativeSocket).createChatDependencies(session,'123',v=>{state=v;});const engine=new sync.ChatSynchronizer(deps);
  engine.start();await new Promise(r=>setImmediate(r));socket.onopen();for(let i=0;i<4;i++)await new Promise(r=>setImmediate(r));assert.deepEqual(state.messages.map(m=>m.body),['처음']);
  messages=[...messages,{messageId:'2',senderId:'8',body:'다음',createdAt:'2026-12-19T00:00:01Z'}];socket.onmessage({data:'{"type":"messages_changed"}'});for(let i=0;i<4;i++)await new Promise(r=>setImmediate(r));assert.deepEqual(state.messages.map(m=>m.body),['처음','다음']);engine.stop();
 });
 it('메시지 POST는 원본 본문과 멱등 키를 헤더에 담는다',async()=>{
  let request;const api=load('android',async(url,options)=>{request={url,options};return {ok:true,json:async()=>({success:true,data:{messageId:'321',createdAt:'2026-12-19T00:00:00Z'}})};},null);
  await api.sendChatMessage(session,'123','안녕','uuid-1');assert.equal(request.url,'https://example.test/proxy/api/v1/appointments/123/messages');assert.equal(request.options.method,'POST');assert.equal(request.options.headers['Idempotency-Key'],'uuid-1');assert.equal(request.options.headers.Authorization,'Bearer test-secret');assert.deepEqual(JSON.parse(request.options.body),{body:'안녕'});
 });
 it('전송 응답이 불완전하면 성공으로 처리하지 않는다',async()=>{
  const api=load('android',async()=>({ok:true,json:async()=>({success:true,data:{}})}),null);await assert.rejects(()=>api.sendChatMessage(session,'1','hello','uuid-2'));
 });
});

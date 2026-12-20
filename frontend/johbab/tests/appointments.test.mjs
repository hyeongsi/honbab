import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import typescript from 'typescript';
import * as sync from '../src/features/chat/realtime/chatSynchronizer.ts';
const options={compilerOptions:{module:typescript.ModuleKind.CommonJS,target:typescript.ScriptTarget.ES2022}};
const transportCode=typescript.transpileModule(await readFile(new URL('../src/features/chat/realtime/chatTransport.ts',import.meta.url),'utf8'),options).outputText;
const listCode=typescript.transpileModule(await readFile(new URL('../src/features/chat/api/appointments.ts',import.meta.url),'utf8'),options).outputText;
function load(fetch){
 const transport={exports:{}};new Function('require','module','exports','fetch','WebSocket',transportCode)(name=>name==='react-native'?{Platform:{OS:'web'}}:sync,transport,transport.exports,fetch,null);
 const list={exports:{}};new Function('require','module','exports','fetch',listCode)(name=>name==='../realtime/chatTransport'?transport.exports:sync,list,list.exports,fetch);return list.exports.fetchAppointments;
}
const session={accountId:'3',apiBaseUrl:'https://example.test',getAccessToken:async()=> 'token'};
const entry={appointmentId:'9',mealTerms:{startAt:'2027-01-01T10:00:00Z',endAt:'2027-01-01T11:00:00Z',food:'한식'},status:'CONFIRMED',sourceType:'RECRUITMENT'};
describe('약속 목록 계약 어댑터',()=>{
 it('인증과 커서를 포함하고 문서상 응답을 해석한다',async()=>{
  let req;const list=load(async(url,options)=>{req={url,options};return {ok:true,json:async()=>({success:true,data:{items:[entry],nextCursor:'next'}})};});
  const result=await list(session,'first',new AbortController().signal);assert.equal(req.url,'https://example.test/api/v1/me/appointments?limit=30&cursor=first');assert.equal(req.options.headers.Authorization,'Bearer token');assert.deepEqual(result,{items:[entry],nextCursor:'next'});
 });
 it('서버에 API가 없으면 가짜 데이터 대신 404를 전달한다',async()=>{
  const list=load(async()=>({ok:false,status:404}));await assert.rejects(()=>list(session,null,new AbortController().signal),{status:404});
 });
 it('응답 구조가 다르면 오해할 수 있는 화면을 만들지 않는다',async()=>{
  const list=load(async()=>({ok:true,json:async()=>({success:true,data:{items:[{appointmentId:'review'}],nextCursor:null}})}));await assert.rejects(()=>list(session,null,new AbortController().signal));
 });
});

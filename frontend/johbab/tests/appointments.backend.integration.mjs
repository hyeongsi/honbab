import { it } from 'node:test';
import assert from 'node:assert/strict';
import { readFile } from 'node:fs/promises';
import typescript from 'typescript';
import * as sync from '../src/features/chat/realtime/chatSynchronizer.ts';
const url=process.env.HONBAB_CONTRACT_URL, actor=process.env.HONBAB_CONTRACT_ACTOR, expected=process.env.HONBAB_CONTRACT_APPOINTMENT;
it('실제 테스트 백엔드 응답을 프론트 약속 목록 어댑터가 읽는다',{skip:!url||!actor||!expected},async()=>{
 const opts={compilerOptions:{module:typescript.ModuleKind.CommonJS,target:typescript.ScriptTarget.ES2022}};
 const transportCode=typescript.transpileModule(await readFile(new URL('../src/features/chat/realtime/chatTransport.ts',import.meta.url),'utf8'),opts).outputText;
 const listCode=typescript.transpileModule(await readFile(new URL('../src/features/chat/api/appointments.ts',import.meta.url),'utf8'),opts).outputText;
 const transport={exports:{}};new Function('require','module','exports','fetch','WebSocket',transportCode)(name=>name==='react-native'?{Platform:{OS:'web'}}:sync,transport,transport.exports,fetch,null);
 const list={exports:{}};new Function('require','module','exports','fetch',listCode)(name=>name==='../realtime/chatTransport'?transport.exports:sync,list,list.exports,fetch);
 const page=await list.exports.fetchAppointments({accountId:actor,apiBaseUrl:url,getAccessToken:async()=>actor},null,new AbortController().signal);
 assert.equal(page.items.length,1);assert.equal(page.items[0].appointmentId,expected);assert.equal(page.items[0].mealTerms.food,'한식');assert.equal(page.items[0].status,'CONFIRMED');assert.equal(page.items[0].sourceType,'RECRUITMENT');assert.equal(page.nextCursor,null);
});

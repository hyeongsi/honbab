import { describe, it } from 'node:test';
import assert from 'node:assert/strict';
import { ChatSynchronizer, ChatRequestError, compareMessageIds } from '../src/features/chat/realtime/chatSynchronizer.ts';
const tick = () => new Promise((resolve) => setImmediate(resolve));
async function settle() { for (let i = 0; i < 8; i++) await tick(); }
const item = (messageId) => ({ messageId, senderId: '4', body: messageId, createdAt: '2026-12-19T00:00:00Z' });
const page = (items, lastMessageId, hasMore = false) => ({ items, lastMessageId, hasMore });
function setup(fetchPage, polling = false) {
 const connections = [], snapshots = [], timers = new Map(); let next = 1;
 const engine = new ChatSynchronizer({ fetchPage, onSnapshot: (v) => snapshots.push(v), connect: async (cb) => { connections.push(cb); return polling ? null : { close() {} }; }, schedule: (fn, delay) => { const id = next++; timers.set(id, { fn, delay }); return id; }, cancel: (id) => timers.delete(id) });
 return { engine, connections, timers, state: () => snapshots.at(-1), run: (delay) => { const found = [...timers].find(([, task]) => task.delay === delay); assert.ok(found); timers.delete(found[0]); found[1].fn(); } };
}
describe('채팅 동기화', () => {
 it('큰 ID를 정렬하고 페이지 내 중복을 제거한다', async () => {
  assert.ok(compareMessageIds('9007199254740993', '9007199254740992') > 0); const calls=[];
  const f=setup(async (c)=>{ calls.push(c); return c==='0'?page([item('2'),item('1'),item('2')],'2',true):page([item('9007199254740993')],'9007199254740993'); });
  f.engine.start();await settle();f.connections[0].onOpen();await settle();assert.equal(f.state().verified,true);assert.deepEqual(calls,['0','2']);assert.deepEqual(f.state().messages.map(m=>m.messageId),['1','2','9007199254740993']);f.engine.stop();
 });
 it('동기화 중 신호가 오면 끝난 뒤 다시 조회한다', async () => {
  let resolve;const first=new Promise(r=>{resolve=r;});const calls=[];const f=setup((c)=>{calls.push(c);return calls.length===1?first:Promise.resolve(page([item('2')],'2'));});
  f.engine.start();await settle();f.connections[0].onOpen();f.connections[0].onMessage('{"type":"messages_changed"}');resolve(page([item('1')],'1'));await settle();assert.deepEqual(calls,['0','1']);assert.deepEqual(f.state().messages.map(m=>m.messageId),['1','2']);f.engine.stop();
 });
 it('끊긴 뒤 재연결하면 마지막 ID부터 누락분을 가져온다', async () => {
  const calls=[];const f=setup(async c=>{calls.push(c);return c==='0'?page([item('1')],'1'):page([item('2')],'2');});
  f.engine.start();await settle();f.connections[0].onOpen();await settle();f.connections[0].onClose(1006);assert.equal(f.state().status,'reconnecting');await settle();f.run(1000);await settle();f.connections[1].onOpen();await settle();assert.deepEqual(calls,['0','1','2']);assert.deepEqual(f.state().messages.map(m=>m.messageId),['1','2']);f.engine.stop();
 });
 it('권한 오류면 대화를 지우고 자동 재연결하지 않는다', async () => {
  let n=0;const f=setup(async()=>{if(++n===1)return page([item('1')],'1');throw new ChatRequestError(403);});
  f.engine.start();await settle();f.connections[0].onOpen();await settle();f.connections[0].onMessage('{"type":"messages_changed"}');await settle();assert.equal(f.state().status,'restricted');assert.equal(f.state().verified,false);assert.deepEqual(f.state().messages,[]);assert.equal(f.timers.size,0);
 });
 it('중단 이후 도착한 응답은 반영하지 않는다', async () => {
  let resolve;const f=setup(()=>new Promise(r=>{resolve=r;}));f.engine.start();await settle();f.connections[0].onOpen();f.engine.stop();resolve(page([item('1')],'1'));await settle();assert.deepEqual(f.state().messages,[]);assert.equal(f.state().status,'stopped');
 });
 it('진행하지 않는 커서는 거부하고 다시 시도한다', async () => {
  let n=0;const f=setup(async()=>++n===1?page([],'0',true):page([item('1')],'1'));f.engine.start();await settle();f.connections[0].onOpen();await settle();assert.equal(f.state().status,'error');f.run(3000);await settle();assert.deepEqual(f.state().messages.map(m=>m.messageId),['1']);f.engine.stop();
 });
 it('웹 폴링은 오류에서 복구한 뒤에도 지속한다', async () => {
  let n=0;const f=setup(async c=>{if(++n===1)throw new Error('offline');return page([],c);},true);f.engine.start();await settle();assert.equal(f.state().status,'error');f.run(3000);await settle();assert.equal(f.state().status,'polling');f.run(10000);await settle();assert.equal(n,3);f.engine.stop();
 });
 it('정책 종료는 반복 연결하지 않는다', async () => {
  const f=setup(async()=>page([item('1')],'1'));f.engine.start();await settle();f.connections[0].onOpen();await settle();f.connections[0].onClose(1008);assert.equal(f.state().status,'restricted');assert.equal(f.state().verified,false);assert.deepEqual(f.state().messages,[]);assert.equal(f.timers.size,0);
 });
 it('웹 폴링은 표시 권한이 줄어든 메시지를 전체 재조회로 제거한다', async () => {
  let calls=0;const f=setup(async c=>{calls++;return calls===1?page([item('1'),item('2')],'2'):page([item('1')],'1');},true);
  f.engine.start();await settle();assert.equal(f.state().messages.length,2);f.run(10000);await settle();assert.deepEqual(f.state().messages.map(m=>m.messageId),['1']);f.engine.stop();
 });
 it('백그라운드 중지 시 대화를 지우고 다시 0부터 조회한다', async () => {
  const calls=[];const f=setup(async c=>{calls.push(c);return page([item('1')],'1');});f.engine.start();await settle();f.connections[0].onOpen();await settle();f.engine.stop();assert.deepEqual(f.state().messages,[]);
  f.engine.start();await settle();f.connections[1].onOpen();await settle();assert.deepEqual(calls,['0','0']);f.engine.stop();
 });
 it('연결이 열리지 않아도 REST 인증 실패를 확인하고 재연결을 중단한다', async () => {
  const f=setup(async()=>{throw new ChatRequestError(401);});f.engine.start();await settle();f.connections[0].onClose(1006);await settle();assert.equal(f.state().status,'restricted');assert.equal(f.timers.size,0);
 });
 it('이전 연결의 늦은 종료와 신호가 재연결을 방해하지 않는다', async () => {
  let n=0;const f=setup(async c=>{n++;return page([],c);});f.engine.start();await settle();const old=f.connections[0];old.onOpen();await settle();old.onClose(1006);await settle();f.run(1000);await settle();f.connections[1].onOpen();await settle();const count=n;
  old.onClose(1008);old.onMessage('{"type":"messages_changed"}');await settle();assert.equal(f.state().status,'connected');assert.equal(n,count);assert.equal(f.timers.size,0);f.engine.stop();
 });
});

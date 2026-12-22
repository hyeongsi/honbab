import { useCallback, useEffect, useState } from 'react';
import { randomUUID } from 'expo-crypto';
import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import type { SendSnapshot } from '../../chat/realtime/chatSendStore';
import { lookupOfferAction, offerChangeScope, offerChangeStore, parseOfferAction, sendOfferAction, type OfferAction } from './offerChangeActions';
import type { ChangeResult } from './offerChanges';

export function useOfferChangeAction(session: ChatSession, type: 'proposal' | 'response', id: string) {
  const scope=offerChangeScope(session,type,id);
  const [snapshot,setSnapshot]=useState<SendSnapshot>(()=>offerChangeStore.snapshot(scope));
  const [storage,setStorage]=useState<'loading'|'ready'|'error'>('loading');
  const [attempt,setAttempt]=useState(0);
  const validateScope=useCallback((action: OfferAction) => {
    if(type==='proposal' ? action.type!=='PROPOSE' || action.appointmentId!==id : action.type==='PROPOSE' || action.changeId!==id) throw new Error('저장된 요청 범위가 일치하지 않습니다.');
    return action;
  },[type,id]);
  useEffect(()=>offerChangeStore.subscribe(scope,setSnapshot),[scope]);
  useEffect(()=>{let mounted=true;void offerChangeStore.restore(scope,session.accountId).then(()=>{
    const saved=offerChangeStore.snapshot(scope);if(saved) validateScope(parseOfferAction(saved.body));
    if(mounted)setStorage('ready');
  }).catch(()=>{if(mounted)setStorage('error');});return()=>{mounted=false;};},[scope,session.accountId,attempt,validateScope]);
  const send=async(action: OfferAction):Promise<ChangeResult | null>=>{
    if(storage!=='ready')throw new Error('저장소가 준비되지 않았습니다.');
    if(offerChangeStore.snapshot(scope)?.phase==='uncertain')throw new Error('기존 요청의 결과를 먼저 확인해 주세요.');
    validateScope(action);let result:ChangeResult|null=null;
    await offerChangeStore.send(scope,session.accountId,JSON.stringify(action),randomUUID,async(body,key)=>{
      const saved=validateScope(parseOfferAction(body));const received=await sendOfferAction(session,saved,key);
      if(saved.type!=='PROPOSE' && received.changeId!==saved.changeId)throw new Error('요청과 다른 결과');result=received;
    });
    if(offerChangeStore.snapshot(scope)?.phase==='sent'){offerChangeStore.acknowledge(scope);return result;}
    if(offerChangeStore.snapshot(scope)?.phase==='rejected')throw new Error('서버가 요청을 거절했습니다.');
    return null;
  };
  const check=async():Promise<ChangeResult | null>=>{
    if(storage!=='ready')throw new Error('저장소가 준비되지 않았습니다.');
    let result:ChangeResult|null=null;
    const status=await offerChangeStore.checkResult(scope,session.accountId,async(body,key)=>{
      const saved=validateScope(parseOfferAction(body));const found=await lookupOfferAction(session,saved,key);
      if(found.status==='CONFIRMED'){if(saved.type!=='PROPOSE' && found.changeId!==saved.changeId)throw new Error('요청과 다른 결과');result={changeId:found.changeId,state:found.state};return 'confirmed';}return 'unknown';
    });
    if(status==='confirmed')offerChangeStore.acknowledge(scope);
    return result;
  };
  const saved=()=>snapshot?.phase==='uncertain' ? validateScope(parseOfferAction(snapshot.body)) : null;
  return {snapshot,storage,retryStorage:()=>{setStorage('loading');setAttempt(n=>n+1);},send,check,saved};
}

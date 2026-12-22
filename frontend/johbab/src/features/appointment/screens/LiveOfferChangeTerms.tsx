import { useRef, useState } from 'react';
import { useRouter } from 'expo-router';
import { AppText, Button, Card, Input } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { isFutureMealPeriod, parseLocalDateTime } from '../../../common/utils/mealDateTime';
import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import { useOfferChangeAction } from '../api/useOfferChangeAction';
import type { OfferAction } from '../api/offerChangeActions';

type Fields = { startDate:string; startTime:string; endDate:string; endTime:string; food:string };
const empty:Fields={startDate:'',startTime:'',endDate:'',endTime:'',food:''};
export function LiveOfferChangeTerms({session,appointmentId}:{session:ChatSession;appointmentId:string}) {
 const router=useRouter();const [fields,setFields]=useState(empty);const [review,setReview]=useState(false);
 const [notice,setNotice]=useState('');const [busy,setBusy]=useState(false);const running=useRef(false);
 const recovery=useOfferChangeAction(session,'proposal',appointmentId);
 const pending=recovery.storage==='ready' && recovery.snapshot?.phase==='uncertain' ? recovery.saved() : null;
 const proposal=pending?.type==='PROPOSE'?pending.proposal:null;
 const change=(name:keyof Fields)=>(value:string)=>{setFields(current=>({...current,[name]:value}));setNotice('');};
 const validate=()=>{if(!fields.food.trim() || fields.food.length>200 || !isFutureMealPeriod(fields)){setNotice('미래의 시작·종료 시간과 200자 이내 음식명을 입력해 주세요.');return false;}setNotice('');return true;};
 const submit=async()=>{
  if(running.current)return;
  let action:OfferAction;
  if(pending)return;
  else {if(!validate())return;const start=parseLocalDateTime(fields.startDate,fields.startTime),end=parseLocalDateTime(fields.endDate,fields.endTime);if(start===null || end===null)return;
   action={type:'PROPOSE',appointmentId,proposal:{startAt:new Date(start).toISOString(),endAt:new Date(end).toISOString(),food:fields.food.trim()}};}
  running.current=true;setBusy(true);setNotice('');
  try {const result=await recovery.send(action);if(result)router.replace({pathname:'/change-response',params:{source:'offer',changeId:result.changeId}});else setNotice('결과를 확인하지 못했어요. 서버 결과를 확인해 주세요.');}
  catch {setNotice('안전한 저장이나 요청을 처리하지 못했어요. 기존 기록을 확인해 주세요.');}
  finally {running.current=false;setBusy(false);}
 };
 const check=async()=>{if(running.current)return;running.current=true;setBusy(true);setNotice('');try{const result=await recovery.check();if(result)router.replace({pathname:'/change-response',params:{source:'offer',changeId:result.changeId}});else setNotice('아직 결과를 확인할 수 없어요. 기존 요청은 보관됩니다.');}catch{setNotice('서버 결과를 확인하지 못했어요. 기존 요청은 보관됩니다.');}finally{running.current=false;setBusy(false);}};
 return <Subscreen title={review || pending?'변경 제안 확인':'식사 조건 변경'}>
  <AppText variant="section">{review || pending?'변경 조건을 확인해 주세요':'변경할 조건을 입력해 주세요'}</AppText>
  <AppText>상대방이 동의하면 변경돼요. 거절하거나 기한이 지나면 기존 약속이 유지돼요.</AppText>
  {recovery.storage==='loading' && <AppText>보관된 요청을 확인하고 있어요.</AppText>}
  {recovery.storage==='error' && <><AppText accessibilityRole="alert">보안 저장소를 확인할 수 없어 변경 요청을 보낼 수 없어요. 웹에서는 보안 저장을 지원하지 않아요.</AppText><Button label="저장소 다시 확인" variant="secondary" onPress={recovery.retryStorage}/></>}
  {recovery.storage==='ready' && (review || pending ? <>
   <Card><AppText variant="bodyStrong">변경 제안</AppText><AppText>{proposal?`${new Date(proposal.startAt).toLocaleString()} ~ ${new Date(proposal.endAt).toLocaleString()}`:`${fields.startDate} ${fields.startTime} ~ ${fields.endDate} ${fields.endTime}`}</AppText><AppText>{proposal?.food ?? fields.food}</AppText></Card>
   {pending ? <><AppText accessibilityRole="alert">이전 요청의 결과가 확인되지 않았어요. 앱을 종료해도 기존 요청은 보관됩니다.</AppText><Button label="서버에서 결과 확인" variant="secondary" disabled={busy} onPress={()=>void check()}/></> : <Button label="변경 제안 보내기" loading={busy} onPress={()=>void submit()}/>}
   <Button label="수정하기" variant="secondary" disabled={!!pending || busy} onPress={()=>setReview(false)}/>
  </> : <>
   <Input label="변경 시작 날짜 (YYYY-MM-DD)" value={fields.startDate} onChangeText={change('startDate')}/><Input label="변경 시작 시간 (HH:mm)" value={fields.startTime} onChangeText={change('startTime')}/>
   <Input label="변경 종료 날짜 (YYYY-MM-DD)" value={fields.endDate} onChangeText={change('endDate')}/><Input label="변경 종료 시간 (HH:mm)" value={fields.endTime} onChangeText={change('endTime')}/><Input label="변경 음식" value={fields.food} onChangeText={change('food')} maxLength={200}/>
   <Button label="내 약속 충돌 확인" variant="secondary" onPress={()=>{if(validate())router.push({pathname:'/appointment-conflicts',params:{startAt:`${fields.startDate} ${fields.startTime}`,endAt:`${fields.endDate} ${fields.endTime}`,excludeAppointmentId:appointmentId}});}}/>
   <Button label="변경 내용 확인" onPress={()=>{if(validate())setReview(true);}}/>
  </>)}
  {!!notice && <AppText accessibilityRole="alert">{notice}</AppText>}
 </Subscreen>;
}

import { useCallback, useEffect, useRef, useState } from 'react';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import { getOfferChange, type ChangeDetail, type Terms } from '../api/offerChanges';
import { useOfferChangeAction } from '../api/useOfferChangeAction';
import type { OfferAction } from '../api/offerChangeActions';

const labels = { PENDING: '응답 대기', APPLIED: '변경 확정', REJECTED: '변경 거절', EXPIRED: '응답 기한 만료', WITHDRAWN: '제안 철회' } as const;
function TermCard({ title, value }: { title: string; value: Terms }) { return <Card><AppText variant="bodyStrong">{title}</AppText><AppText>{new Date(value.startAt).toLocaleString()} ~ {new Date(value.endAt).toLocaleString()}</AppText><AppText>{value.food}</AppText></Card>; }
export function LiveOfferChangeResponse({ session, changeId }: { session: ChatSession; changeId: string }) {
  const [detail, setDetail] = useState<ChangeDetail | null>(null); const [state, setState] = useState<'loading' | 'ready' | 'error'>('loading');
  const [notice, setNotice] = useState(''); const [busy, setBusy] = useState(false); const [reject, setReject] = useState(false); const sending = useRef(false);
  const recovery=useOfferChangeAction(session,'response',changeId);
  const pending=recovery.storage==='ready' && recovery.snapshot?.phase==='uncertain' ? recovery.saved() : null;
  const load = useCallback(async (signal?: AbortSignal) => { setState('loading'); try { const result = await getOfferChange(session, changeId, signal); if (!signal?.aborted) { setDetail(result); setState('ready'); } } catch { if (!signal?.aborted) { setDetail(null); setState('error'); } } }, [session, changeId]);
  useEffect(() => { const controller = new AbortController(); queueMicrotask(() => { if (!controller.signal.aborted) void load(controller.signal); }); return () => controller.abort(); }, [load]);
  const action = async (choice: 'AGREE' | 'REJECT' | 'WITHDRAW') => {
    if (!detail || sending.current) return; sending.current = true; setBusy(true); setNotice('');
    try {
      const request:OfferAction=pending ?? (choice==='WITHDRAW'?{type:'WITHDRAW',appointmentId:detail.appointmentId,changeId}:{type:'RESPOND',appointmentId:detail.appointmentId,changeId,decision:choice});
      const result=await recovery.send(request);
      if(result)await load();else setNotice('요청 결과를 확인하지 못했어요. 기존 요청을 확인해 주세요.');
    } catch { setNotice('요청 결과를 확인하지 못했어요. 서버에서 결과를 확인해 주세요.'); }
    finally { sending.current = false; setBusy(false); }
  };
  const check=async()=>{if(sending.current)return;sending.current=true;setBusy(true);setNotice('');try{const result=await recovery.check();if(result)await load();else setNotice('아직 결과를 확인할 수 없어요. 기존 요청은 보관됩니다.');}catch{setNotice('결과를 확인하지 못했어요. 기존 요청은 보관됩니다.');}finally{sending.current=false;setBusy(false);}};
  return <Subscreen title="변경 제안 확인">
    {state === 'loading' && <AppText>변경 제안을 불러오고 있어요.</AppText>}
    {state === 'error' && <><AppText accessibilityRole="alert">변경 제안을 불러오지 못했어요. 로그인과 접근 권한을 확인해 주세요.</AppText><Button label="다시 시도" variant="secondary" onPress={() => void load()}/></>}
    {state === 'ready' && detail && <><Badge label={labels[detail.state]} tone={detail.state === 'PENDING' ? 'accent' : 'neutral'}/>
      <TermCard title="기존 약속" value={detail.baseTerms}/><TermCard title="변경 제안" value={detail.proposedTerms}/>
      <AppText>응답 기한 · {new Date(detail.deadlineAt).toLocaleString()}</AppText>
      <AppText>상대가 동의하면 변경돼요. 거절하거나 기한이 지나면 기존 약속은 유지돼요.</AppText>
      {recovery.storage==='loading' && <AppText>보관된 요청을 확인하고 있어요.</AppText>}
      {recovery.storage==='error' && <><AppText accessibilityRole="alert">보안 저장소를 사용할 수 없어 응답할 수 없어요. 웹에서는 보안 저장을 지원하지 않아요.</AppText><Button label="저장소 다시 확인" variant="secondary" onPress={recovery.retryStorage}/></>}
      {pending && <><AppText accessibilityRole="alert">이전 응답 결과가 확인되지 않았어요. 기존 요청을 확인해 주세요.</AppText><Button label="서버에서 결과 확인" variant="secondary" disabled={busy} onPress={()=>void check()}/></>}
      {!pending && recovery.storage==='ready' && detail.state === 'PENDING' && (detail.proposer ? <Button label="변경 제안 철회" variant="secondary" loading={busy} onPress={() => void action('WITHDRAW')}/> : <><Button label="변경에 동의" loading={busy} onPress={() => void action('AGREE')}/><Button label="변경 거절" variant="secondary" disabled={busy} onPress={() => setReject(true)}/></>)}
      <Button label="상태 새로고침" variant="secondary" disabled={busy} onPress={() => void load()}/>
    </>}
    {!!notice && <AppText accessibilityRole="alert">{notice}</AppText>}
    <ConfirmDialog visible={reject} title="변경을 거절할까요?" confirmLabel="변경 거절" onCancel={() => setReject(false)} onConfirm={() => { setReject(false); void action('REJECT'); }}>거절해도 기존 약속은 유지돼요.</ConfirmDialog>
  </Subscreen>;
}

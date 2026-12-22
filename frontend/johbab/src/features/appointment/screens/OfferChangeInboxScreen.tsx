import { useEffect, useState } from 'react';
import { useRouter } from 'expo-router';
import { AppText, Button, Card } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { useChatSession } from '../../chat/realtime/ChatSessionContext';
import type { ChatSession } from '../../chat/realtime/ChatSessionContext';
import { listOfferChangeNotifications, type OfferNotification } from '../api/offerChanges';

export default function OfferChangeInboxScreen() {
  const session = useChatSession();
  if (!session) return <Subscreen title="약속 변경 알림"><AppText>로그인 연결 후 약속 변경 알림을 확인할 수 있어요.</AppText></Subscreen>;
  return <SessionInbox key={`${session.accountId}:${session.apiBaseUrl}`} session={session}/>;
}
function SessionInbox({ session }: { session: ChatSession }) {
  const router = useRouter();
  const [items, setItems] = useState<OfferNotification[]>([]); const [cursor, setCursor] = useState<string | null>(null);
  const [status, setStatus] = useState<'loading' | 'ready' | 'error'>('loading'); const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const controller = new AbortController();
    queueMicrotask(() => { if (controller.signal.aborted) return; setStatus('loading');
      listOfferChangeNotifications(session, null, controller.signal).then(page => { if (!controller.signal.aborted) { setItems(page.items); setCursor(page.nextBefore); setStatus('ready'); } }).catch(() => { if (!controller.signal.aborted) setStatus('error'); }); });
    return () => controller.abort();
  }, [session, attempt]);
  const more = async () => {
    if (!session || !cursor) return; setStatus('loading');
    try { const page=await listOfferChangeNotifications(session,cursor); setItems(current=>[...current,...page.items]); setCursor(page.nextBefore); setStatus('ready'); } catch { setStatus('error'); }
  };
  return <Subscreen title="약속 변경 알림">
    {status === 'loading' && <AppText>알림을 불러오고 있어요.</AppText>}
    {status === 'error' && <><AppText accessibilityRole="alert">알림을 불러오지 못했어요.</AppText><Button label="다시 시도" variant="secondary" onPress={() => setAttempt(value => value + 1)}/></>}
    {status === 'ready' && !items.length && <AppText>{cursor ? '이 페이지에 변경 알림이 없어요. 이전 알림을 더 확인해 주세요.' : '약속 변경 알림이 없어요.'}</AppText>}
    {status === 'ready' && items.map(item => <Card key={item.id}><AppText variant="bodyStrong">{item.kind === 'OFFER_CHANGE_PROPOSED' ? '약속 조건 변경 제안' : item.kind === 'OFFER_CHANGE_WITHDRAWN' ? '변경 제안 철회' : '변경 제안 결과'}</AppText><AppText>{new Date(item.createdAt).toLocaleString()}</AppText><Button label="변경 제안 보기" variant="secondary" onPress={() => router.push({ pathname: '/change-response', params: { source: 'offer', changeId: item.resourceId } })}/></Card>)}
    {status === 'ready' && cursor && <Button label="이전 알림 더 보기" variant="secondary" onPress={() => void more()}/>}
  </Subscreen>;
}

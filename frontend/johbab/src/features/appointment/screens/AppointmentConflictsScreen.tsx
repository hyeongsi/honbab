import { useEffect, useState } from 'react';
import { useLocalSearchParams } from 'expo-router';
import { AppText, Button, Card } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { fetchAppointmentConflicts, type AppointmentConflict } from '../api/conflicts';
import { useChatSession } from '../../chat/realtime/ChatSessionContext';
import { tokenFor } from '../../chat/realtime/chatTransport';

export default function AppointmentConflictsScreen() {
  const { startAt, endAt, excludeAppointmentId } = useLocalSearchParams<{ startAt?: string; endAt?: string; excludeAppointmentId?: string }>();
  const session = useChatSession();
  const [items, setItems] = useState<AppointmentConflict[]>([]);
  const [cursor, setCursor] = useState<string | null>(null);
  const [status, setStatus] = useState<'unavailable' | 'loading' | 'ready' | 'error'>('unavailable');
  const [attempt, setAttempt] = useState(0);
  useEffect(() => {
    const abort = new AbortController();
    queueMicrotask(() => {
      if (abort.signal.aborted) return;
      if (!session || !startAt || !endAt) { setStatus('unavailable'); return; }
      const start = new Date(startAt.replace(' ', 'T'));
      const end = new Date(endAt.replace(' ', 'T'));
      if (!Number.isFinite(start.getTime()) || !Number.isFinite(end.getTime()) || end <= start) { setStatus('error'); return; }
      setStatus('loading'); setItems([]); setCursor(null);
      tokenFor(session).then(accessToken => fetchAppointmentConflicts({ baseUrl: session.apiBaseUrl, accessToken, startAt: start.toISOString(), endAt: end.toISOString(), excludeAppointmentId, signal: abort.signal }))
        .then(page => { if (!abort.signal.aborted) { setItems(page.items); setCursor(page.nextCursor); setStatus('ready'); } })
        .catch(() => { if (!abort.signal.aborted) setStatus('error'); });
    });
    return () => abort.abort();
  }, [session, startAt, endAt, excludeAppointmentId, attempt]);
  const loadMore = async () => {
    if (!session || !cursor || !startAt || !endAt) return;
    setStatus('loading');
    try {
      const accessToken = await tokenFor(session);
      const page = await fetchAppointmentConflicts({ baseUrl: session.apiBaseUrl, accessToken, startAt: new Date(startAt.replace(' ', 'T')).toISOString(), endAt: new Date(endAt.replace(' ', 'T')).toISOString(), excludeAppointmentId, cursor });
      setItems(previous => [...previous, ...page.items]); setCursor(page.nextCursor); setStatus('ready');
    } catch { setStatus('error'); }
  };
  return <Subscreen title="내 약속 충돌 확인">
    <AppText variant="section">선택한 시간의 약속</AppText>
    <Card><AppText>{startAt || '시작 시간 없음'} ~ {endAt || '종료 시간 없음'}</AppText></Card>
    {status === 'unavailable' && <AppText accessibilityLiveRegion="polite">로그인과 서버 연결이 준비되면 이 시간에 겹치는 내 확정 약속을 확인할 수 있어요.</AppText>}
    {status === 'loading' && <AppText accessibilityLiveRegion="polite">약속을 불러오는 중이에요.</AppText>}
    {status === 'error' && <><AppText accessibilityLiveRegion="polite">약속을 불러오지 못했어요.</AppText><Button label="다시 시도" variant="secondary" onPress={() => setAttempt(value => value + 1)}/></>}
    {status === 'ready' && items.length === 0 && <AppText>겹치는 확정 약속이 없어요.</AppText>}
    {items.map(item => <Card key={item.appointmentId}><AppText variant="bodyStrong">{item.food}</AppText><AppText>{new Date(item.startAt).toLocaleString()} ~ {new Date(item.endAt).toLocaleString()}</AppText></Card>)}
    {status === 'ready' && cursor && <Button label="더 보기" variant="secondary" onPress={loadMore}/>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>변경 확정 시 서버에서 충돌을 다시 검사합니다.</AppText>
  </Subscreen>;
}

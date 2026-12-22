import { useCallback, useEffect, useRef, useState } from 'react';
import { useRouter } from 'expo-router';
import { ScrollView, StyleSheet, View } from 'react-native';
import { AppScreen } from '../../../common/components/AppScreen';
import { AppText, Button, ScreenHeader } from '../../../common/components';
import { ChatListItem } from '../../../common/components/patterns';
import { primitive, semantic } from '../../../common/theme/tokens';
import { fetchAppointments, type AppointmentItem } from '../api/appointments';
import type { ChatSession } from '../realtime/ChatSessionContext';
export function LiveChatList({ session }: { session: ChatSession }) {
  const router = useRouter();
  const [items, setItems] = useState<AppointmentItem[]>([]); const [cursor, setCursor] = useState<string | null>(null);
  const [state, setState] = useState<'loading' | 'ready' | 'error'>('loading'); const [loadingMore, setLoadingMore] = useState(false);
  const controller = useRef<AbortController | null>(null);
  const load = useCallback(async (next: string | null) => {
    controller.current?.abort(); const active = new AbortController(); controller.current = active;
    if (next === null) setState('loading'); else setLoadingMore(true);
    try {
      const page = await fetchAppointments(session, next, active.signal); if (active.signal.aborted) return;
      if (next !== null && page.nextCursor === next) throw new Error('변경되지 않은 커서');
      setItems((previous) => {
        const merged = new Map((next === null ? [] : previous).map((item) => [item.appointmentId, item]));
        for (const item of page.items) merged.set(item.appointmentId, item);
        return [...merged.values()];
      });
      setCursor(page.nextCursor); setState('ready');
    } catch {
      if (!active.signal.aborted) { setItems([]); setCursor(null); setState('error'); }
    } finally { if (!active.signal.aborted) setLoadingMore(false); }
  }, [session]);
  useEffect(() => {
    let cancelled = false;
    queueMicrotask(() => { if (!cancelled) void load(null); });
    return () => { cancelled = true; controller.current?.abort(); };
  }, [load]);
  return <AppScreen activeRoute="chat"><ScreenHeader title="채팅" subtitle={'확정된 식사 일정에 대해\n메이트들과 대화해요.'}/>
    <ScrollView contentContainerStyle={styles.content}>
      <Button label="약속 변경 알림" variant="secondary" onPress={() => router.push('/offer-change-inbox')}/>
      {state === 'loading' && <AppText>약속을 불러오고 있어요.</AppText>}
      {state === 'error' && <><AppText accessibilityRole="alert">약속 목록을 불러오지 못했어요.</AppText><Button label="다시 시도" variant="secondary" onPress={() => void load(null)}/></>}
      {state === 'ready' && items.length === 0 && <AppText>{cursor === null ? '표시할 약속이 없어요.' : '표시할 수 있는 약속을 더 확인해 주세요.'}</AppText>}
      <View>{items.map((item) => <View key={item.appointmentId}><ChatListItem title={`${item.mealTerms.food} · ${new Date(item.mealTerms.startAt).toLocaleString()}`} preview={item.status === 'CANCELLED' ? '취소된 약속 · 이전 대화 확인' : '약속 대화 확인'} time="" avatars={[null]} onPress={() => router.push({ pathname: '/conversation/[id]', params: { id: item.appointmentId, title: `${item.mealTerms.food} 약속`, source: 'server' } })}/>{item.sourceType === 'OFFER' && item.status === 'CONFIRMED' && <Button label="식사 조건 변경" variant="secondary" onPress={() => router.push({ pathname: '/change-terms', params: { source: 'offer', appointmentId: item.appointmentId } })}/>}</View>)}</View>
      {state === 'ready' && cursor !== null && <Button label="더 보기" variant="secondary" loading={loadingMore} onPress={() => void load(cursor)}/>}
      <AppText variant="caption" style={styles.note}>대화 내용과 접근 가능 여부는 약속을 선택할 때 확인해요.</AppText>
    </ScrollView>
  </AppScreen>;
}
const styles = StyleSheet.create({ content: { paddingHorizontal: primitive.space.x4, paddingTop: primitive.space.x4, paddingBottom: primitive.space.x6, gap: primitive.space.x6 }, note: { color: semantic.color.textSecondary } });

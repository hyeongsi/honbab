import { useEffect, useRef, useState } from 'react';
import { useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { randomUUID } from 'expo-crypto';
import { AppState, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText, Button, Card, Input } from '../../../common/components';
import { component, semantic } from '../../../common/theme/tokens';
import type { ChatSession } from '../realtime/ChatSessionContext';
import { createChatDependencies, lookupChatMessage, sendChatMessage } from '../realtime/chatTransport';
import { chatSendScope, type SendSnapshot } from '../realtime/chatSendStore';
import { chatSendStore } from '../realtime/chatSendRegistry';
import { ChatSynchronizer, type ChatSnapshot } from '../realtime/chatSynchronizer';

const initial: ChatSnapshot = { messages: [], status: 'connecting', syncing: true, verified: false };
const labels = { connecting: '연결 중이에요.', connected: '연결되었어요.', reconnecting: '연결을 다시 시도하고 있어요.', polling: '주기적으로 새 대화를 확인하고 있어요.', restricted: '대화를 확인할 수 없어요. 로그인 또는 접근 권한을 확인해 주세요.', error: '대화를 불러오지 못해 다시 시도하고 있어요.', stopped: '연결이 중지되었어요.' } as const;
export function LiveConversation({ session, appointmentId, title }: { session: ChatSession; appointmentId: string; title: string }) {
  const router = useRouter();
  const [snapshot, setSnapshot] = useState<ChatSnapshot>(initial);
  const engineRef = useRef<ChatSynchronizer | null>(null);
  const scope = chatSendScope(session.accountId, session.apiBaseUrl, appointmentId);
  const [draft, setDraft] = useState('');
  const [sendState, setSendState] = useState<SendSnapshot>(() => chatSendStore.snapshot(scope));
  const [sendNotice, setSendNotice] = useState('');
  const [storageState, setStorageState] = useState<'loading' | 'ready' | 'error'>('loading');
  const [restoreAttempt, setRestoreAttempt] = useState(0);
  useEffect(() => chatSendStore.subscribe(scope, (value) => {
    setSendState(value);
    if (value?.phase === 'uncertain' || value?.phase === 'sending' || value?.phase === 'rejected') setDraft(value.body);
    if (value?.phase === 'sent') {
      setDraft(''); setSendNotice('메시지를 전송했어요.'); engineRef.current?.requestSync(); chatSendStore.acknowledge(scope);
    }
  }), [scope]);
  useEffect(() => {
    if (!snapshot.verified) return;
    let mounted = true;
    void chatSendStore.restore(scope, session.accountId).then(() => { if (mounted) setStorageState('ready'); }).catch(() => { if (mounted) setStorageState('error'); });
    return () => { mounted = false; };
  }, [scope, session.accountId, restoreAttempt, snapshot.verified]);
  const sendMessage = () => {
    setSendNotice('');
    void chatSendStore.send(scope, session.accountId, sendState?.phase === 'uncertain' ? sendState.body : draft, randomUUID,
      (body, key) => sendChatMessage(session, appointmentId, body, key)).catch(() => { setStorageState('error'); setSendNotice('안전하게 저장하지 못해 전송하지 않았어요.'); });
  };
  const checkResult = () => {
    setSendNotice('');
    void chatSendStore.checkResult(scope, session.accountId, (body, key) => lookupChatMessage(session, appointmentId, body, key))
      .then((result) => { if (result === 'unknown') setSendNotice('아직 전송 결과를 확인할 수 없어요. 기존 메시지로 다시 확인해 주세요.'); })
      .catch(() => setSendNotice('전송 결과 조회에 실패했어요. 메시지는 보관됩니다.'));
  };
  useEffect(() => {
    let mounted = true;
    let engine: ChatSynchronizer;
    try {
      engine = new ChatSynchronizer(createChatDependencies(session, appointmentId, (value) => { if (mounted) setSnapshot(value); }));
    } catch {
      queueMicrotask(() => { if (mounted) setSnapshot({ messages: [], status: 'error', syncing: false, verified: false }); });
      return () => { mounted = false; };
    }
    engineRef.current = engine;
    if (AppState.currentState !== 'background') engine.start();
    const subscription = AppState.addEventListener('change', (state) => { if (state === 'active') engine.start(); else engine.stop(); });
    return () => { mounted = false; subscription.remove(); engine.stop(); engineRef.current = null; };
  }, [session, appointmentId]);
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={() => router.canGoBack() ? router.back() : router.replace('/chat')} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong" numberOfLines={1} style={styles.title}>{title}</AppText></View>
    <ScrollView contentContainerStyle={styles.content}>
      <AppText variant="caption" accessibilityLiveRegion="polite" style={styles.muted}>{labels[snapshot.status]}</AppText>
      {snapshot.syncing && <AppText>대화를 확인하고 있어요.</AppText>}
      {!snapshot.syncing && snapshot.status !== 'restricted' && snapshot.messages.length === 0 && <AppText>아직 확인된 대화가 없어요.</AppText>}
      {snapshot.messages.map((message) => <Card key={message.messageId}><AppText variant="caption" style={styles.muted}>{message.senderId === session.accountId ? '나' : '참여자'} · {new Date(message.createdAt).toLocaleString()}</AppText><AppText>{message.body}</AppText></Card>)}
      {(snapshot.status === 'restricted' || snapshot.status === 'error') && <Button variant="secondary" label="다시 시도" onPress={() => engineRef.current?.retry()}/>}

    </ScrollView>
    <View style={styles.compose}>
      {snapshot.verified && sendState?.phase === 'uncertain' && <AppText accessibilityRole="alert">전송 결과를 확인하지 못했어요. 같은 메시지로 다시 확인해 주세요.</AppText>}
      {snapshot.verified && storageState === 'ready' && sendState?.phase === 'uncertain' && <Button variant="secondary" label="서버에서 전송 결과 확인" onPress={checkResult}/>}
      {snapshot.verified && sendState?.phase === 'rejected' && <AppText accessibilityRole="alert">전송할 수 없어요. 로그인과 약속 상태를 확인해 주세요.</AppText>}
      {storageState === 'loading' && <AppText>전송 기록을 확인하고 있어요.</AppText>}
      {storageState === 'error' && <><AppText accessibilityRole="alert">보안 저장소를 확인할 수 없어 메시지 전송이 중단되었어요.</AppText><Button variant="secondary" label="저장소 다시 확인" onPress={() => { setStorageState('loading'); setRestoreAttempt((value) => value + 1); }}/></>}
      {!!sendNotice && <AppText accessibilityLiveRegion="polite">{sendNotice}</AppText>}
      <Input label="메시지" value={snapshot.verified ? draft : ''} onChangeText={(value) => { setDraft(value); setSendNotice(''); }} maxLength={2000} editable={sendState?.phase !== 'sending' && sendState?.phase !== 'uncertain' && snapshot.status !== 'restricted' && storageState === 'ready' && snapshot.verified}/>
      <Button label={sendState?.phase === 'uncertain' ? '같은 메시지 다시 확인' : '보내기'} loading={sendState?.phase === 'sending'} disabled={!draft.trim() || snapshot.status === 'restricted' || storageState !== 'ready' || !snapshot.verified} onPress={sendMessage}/>
    </View>
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background }, container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight }, back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' }, title: { flex: 1, minWidth: 0 },
  content: { padding: semantic.space.screen, gap: semantic.space.section }, compose: { padding: semantic.space.screen, gap: semantic.space.inline, borderTopWidth: 1, borderColor: semantic.color.borderDecorative }, muted: { color: semantic.color.textSecondary },
});

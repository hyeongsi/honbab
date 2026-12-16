import { useState } from 'react';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText } from '../../../common/components';
import { component, semantic } from '../../../common/theme/tokens';
import { ConversationStateView, conversationStates, type ConversationAction, type ConversationState } from './ConversationStateView';

export default function ConversationScreen() {
  const router = useRouter();
  const { id, title, reviewState } = useLocalSearchParams<{ id?: string; title?: string; reviewState?: string }>();
  const [text, setText] = useState('');
  const [notice, setNotice] = useState('');
  // A query parameter is only a development fixture, never an access decision.
  const state: ConversationState = __DEV__ && conversationStates.some((item) => item === reviewState) ? reviewState as ConversationState : 'active';
  const onAction = (action: ConversationAction) => {
    if (action === 'appointment') router.push({ pathname: '/appointment-detail', params: { id: id || 'review', title: title || '약속 채팅' } });
    else if (action === 'report') router.push('/report-target');
    else if (action === 'retry') setNotice('대화 조회 기능이 아직 연결되지 않았습니다.');
    else setNotice('채팅 기능이 아직 연결되지 않아 전송되지 않았습니다.');
  };
  const viewProps = { state, title: title || '약속 채팅', message: '반가워요. 약속한 장소에서 만나요.', input: text, onInputChange: (value: string) => { setText(value); setNotice(''); }, onAction };
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={() => router.canGoBack() ? router.back() : router.replace('/chat')} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong" numberOfLines={1} style={styles.title}>{title || '약속 채팅'}</AppText></View>
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      <ConversationStateView {...viewProps} part="body"/>
      <AppText variant="caption" style={styles.muted}>검수용 대화입니다. 실제 메시지는 조회하거나 전송하지 않습니다.</AppText>
    </ScrollView>
    {state !== 'loading' && state !== 'error' && <View style={styles.compose}><ConversationStateView {...viewProps} part="composer"/></View>}
    {!!notice && <AppText accessibilityLiveRegion="polite" style={styles.notice}>{notice}</AppText>}
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background }, container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight }, back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' }, title: { flex: 1, minWidth: 0 },
  content: { padding: semantic.space.screen, gap: semantic.space.section }, compose: { gap: semantic.space.inline, padding: semantic.space.screen, borderTopWidth: 1, borderColor: semantic.color.borderDecorative }, muted: { color: semantic.color.textSecondary }, notice: { color: semantic.color.textSecondary, paddingHorizontal: semantic.space.screen, paddingBottom: semantic.space.inline },
});

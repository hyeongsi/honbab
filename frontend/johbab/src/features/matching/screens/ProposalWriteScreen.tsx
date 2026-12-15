import { useRef, useState } from 'react';
import { usePreventRemove, useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText, Button, Input } from '../../../common/components';
import { component, semantic } from '../../../common/theme/tokens';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { isFutureMealPeriod, suggestEndTime } from '../../../common/utils/mealDateTime';

type Fields = { startDate: string; startTime: string; endDate: string; endTime: string; food: string; area: string; meeting: string };
const initial: Fields = { startDate: '', startTime: '', endDate: '', endTime: '', food: '', area: '', meeting: '' };

export default function ProposalWriteScreen() {
  const router = useRouter();
  const [fields, setFields] = useState(initial);
  const [endEdited, setEndEdited] = useState(false);
  const [notice, setNotice] = useState('');
  const [confirmExit, setConfirmExit] = useState(false);
  const pendingRemoval = useRef<(() => void) | null>(null);
  const hasChanges = Object.values(fields).some((value) => value.trim());
  const disablePrevention = usePreventRemove(hasChanges, ({ repeat }) => { pendingRemoval.current = repeat; setConfirmExit(true); });
  const back = () => {
    if (hasChanges) { pendingRemoval.current = null; setConfirmExit(true); return; }
    if (router.canGoBack()) router.back(); else router.replace('/matching');
  };
  const leave = () => {
    setConfirmExit(false); disablePrevention();
    if (pendingRemoval.current) { const repeat = pendingRemoval.current; pendingRemoval.current = null; repeat(); }
    else if (router.canGoBack()) router.back(); else router.replace('/matching');
  };
  const change = (name: keyof Fields) => (value: string) => {
    if (name === 'endDate' || name === 'endTime') setEndEdited(true);
    setFields((current) => {
      const next = { ...current, [name]: value };
      const suggestion = !endEdited && (name === 'startDate' || name === 'startTime') ? suggestEndTime(next.startDate, next.startTime) : null;
      return suggestion ? { ...next, ...suggestion } : next;
    });
    setNotice('');
  };
  const submit = () => {
    if (!Object.values(fields).every((value) => value.trim())) { setNotice('필수 항목을 모두 입력해 주세요.'); return; }

    if (!isFutureMealPeriod(fields)) { setNotice('미래의 시작 시간과 그보다 늦은 종료 시간을 입력해 주세요.'); return; }
    setNotice('제안 기능이 아직 연결되지 않아 전송되지 않았습니다.');
  };
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={back} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong">식사 제안</AppText></View>
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      <AppText variant="section">식사 제안</AppText><AppText>지우님에게 제안해요.</AppText>
      <Input label="시작 날짜 · 필수 (YYYY-MM-DD)" value={fields.startDate} onChangeText={change('startDate')} placeholder="2027-01-01"/>
      <Input label="시작 시간 · 필수 (HH:mm)" value={fields.startTime} onChangeText={change('startTime')} placeholder="12:00"/>
      <Input label="종료 날짜 · 필수 (YYYY-MM-DD)" value={fields.endDate} onChangeText={change('endDate')} placeholder="2027-01-01"/>
      <Input label="종료 시간 · 필수 (HH:mm)" value={fields.endTime} onChangeText={change('endTime')} placeholder="13:00"/>
      <Input label="음식 종류 · 필수" value={fields.food} onChangeText={change('food')}/><Input label="지역 · 필수" value={fields.area} onChangeText={change('area')}/><Input label="만남 지점 · 필수" value={fields.meeting} onChangeText={change('meeting')} placeholder="예: 역 출구 앞"/>
      <AppText variant="caption" style={styles.muted}>식당은 만나서 정해도 돼요. 상대가 수락하면 바로 약속이 확정돼요.</AppText>
      {!!notice && <AppText accessibilityLiveRegion="polite" style={styles.error}>{notice}</AppText>}<Button label="식사 제안 보내기" onPress={submit}/>
      <AppText variant="caption" style={styles.muted}>검수용 화면이며 실제 제안이 전송되지 않습니다.</AppText>
    </ScrollView>
    <ConfirmDialog visible={confirmExit} title="작성을 그만둘까요?" confirmLabel="나가기" onCancel={() => { pendingRemoval.current = null; setConfirmExit(false); }} onConfirm={leave}>나가면 작성한 내용이 사라져요.</ConfirmDialog>
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background }, container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight }, back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' },
  content: { padding: semantic.space.screen, gap: semantic.space.item }, muted: { color: semantic.color.textSecondary }, error: { color: semantic.color.error },
});


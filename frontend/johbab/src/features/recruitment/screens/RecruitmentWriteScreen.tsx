import { useRef, useState } from 'react';
import { usePreventRemove, useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText, Button, Card, Chip, Input } from '../../../common/components';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { isFutureMealPeriod, suggestEndTime } from '../../../common/utils/mealDateTime';

type Fields = { title: string; description: string; startDate: string; startTime: string; endDate: string; endTime: string; food: string; area: string; meeting: string };
const initial: Fields = { title: '', description: '', startDate: '', startTime: '', endDate: '', endTime: '', food: '', area: '', meeting: '' };

export default function RecruitmentWriteScreen() {
  const router = useRouter();
  const [fields, setFields] = useState(initial);
  const [endEdited, setEndEdited] = useState(false);
  const [capacity, setCapacity] = useState(2);
  const [preview, setPreview] = useState(false);
  const [notice, setNotice] = useState('');
  const [confirmExit, setConfirmExit] = useState(false);
  const pendingRemoval = useRef<(() => void) | null>(null);
  const hasChanges = Object.values(fields).some((value) => value.trim()) || capacity !== 2;
  const disablePrevention = usePreventRemove(hasChanges, ({ repeat }) => { pendingRemoval.current = repeat; setConfirmExit(true); });
  const change = (name: keyof Fields) => (value: string) => {
    if (name === 'endDate' || name === 'endTime') setEndEdited(true);
    setFields((current) => {
      const next = { ...current, [name]: value };
      const suggestion = !endEdited && (name === 'startDate' || name === 'startTime') ? suggestEndTime(next.startDate, next.startTime) : null;
      return suggestion ? { ...next, ...suggestion } : next;
    });
    setNotice('');
  };
  const back = () => {
    if (preview) { setPreview(false); setNotice(''); return; }
    if (hasChanges) { pendingRemoval.current = null; setConfirmExit(true); return; }
    if (router.canGoBack()) router.back(); else router.replace('/recruitment');
  };
  const check = () => {
    const { title, startDate, startTime, endDate, endTime, food, area } = fields;
    if (![title, startDate, startTime, endDate, endTime, food, area].every((value) => value.trim())) { setNotice('필수 항목을 모두 입력해 주세요.'); return false; }

    if (!isFutureMealPeriod(fields)) { setNotice('미래의 시작 시간과 그보다 늦은 종료 시간을 입력해 주세요.'); return false; }
    setNotice(''); return true;
  };
  const leave = () => {
    setFields(initial); setCapacity(2); setConfirmExit(false); disablePrevention();
    if (pendingRemoval.current) { const repeat = pendingRemoval.current; pendingRemoval.current = null; repeat(); }
    else if (router.canGoBack()) router.back(); else router.replace('/recruitment');
  };

  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={back} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong">{preview ? '공개 내용 미리보기' : '모집글 작성'}</AppText></View>
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      {confirmExit ? <><AppText variant="section">작성을 그만둘까요?</AppText><AppText>나가면 작성한 내용이 사라져요.</AppText><Button label="계속 작성" onPress={() => setConfirmExit(false)}/><Button label="나가기" variant="secondary" onPress={leave}/></> : preview ? <>
        <AppText variant="section">{fields.title || '제목 미입력'}</AppText><Card><View style={styles.stack}><AppText>{fields.description || '설명 없음'}</AppText><AppText>{fields.startDate} {fields.startTime} ~ {fields.endDate} {fields.endTime}</AppText><AppText>{fields.food} · {fields.area}</AppText><AppText>총 {capacity}명 · 작성자 포함</AppText></View></Card><AppText variant="caption" style={styles.muted}>만남 장소는 승인 전 공개되지 않아요. 공개 입력란에 직접 적은 장소는 숨겨지지 않아요.</AppText><Button label="수정하기" variant="secondary" onPress={() => setPreview(false)}/>
      </> : <>
        <AppText variant="caption" style={styles.muted}>제목·설명·음식·모집 동네는 승인 전에도 공개돼요. 실제 만날 장소는 만남 장소란에 적어 주세요.</AppText>
        <Input label="모집 제목 · 필수" value={fields.title} onChangeText={change('title')} placeholder="어떤 식사를 함께하고 싶나요?"/>
        <Input label="모집 설명 · 선택" value={fields.description} onChangeText={change('description')} multiline/>
        <Input label="시작 날짜 · 필수 (YYYY-MM-DD)" value={fields.startDate} onChangeText={change('startDate')} placeholder="2027-01-01"/>
        <Input label="시작 시간 · 필수 (HH:mm)" value={fields.startTime} onChangeText={change('startTime')} placeholder="12:00"/>
        <Input label="종료 날짜 · 필수 (YYYY-MM-DD)" value={fields.endDate} onChangeText={change('endDate')} placeholder="2027-01-01"/>
        <Input label="종료 시간 · 필수 (HH:mm)" value={fields.endTime} onChangeText={change('endTime')} placeholder="13:00"/>
        <Input label="음식 종류 · 필수" value={fields.food} onChangeText={change('food')} placeholder="예: 한식"/>
        <Input label="모집 동네 · 필수" value={fields.area} onChangeText={change('area')}/>
        <Input label="만남 장소 · 선택" value={fields.meeting} onChangeText={change('meeting')}/>
        <AppText variant="caption" style={styles.muted}>만남 장소는 승인된 참여자만 볼 수 있어요.</AppText>
        <AppText variant="label">총인원 · 작성자 포함 · 필수</AppText><View style={styles.row}>{[2, 3, 4].map((n) => <Chip key={n} label={`${n}명`} selected={capacity === n} onPress={() => setCapacity(n)}/>)}</View>
        {!!notice && <AppText accessibilityLiveRegion="polite" style={styles.error}>{notice}</AppText>}
        <Button label="공개 내용 미리보기" variant="secondary" onPress={() => { if (check()) setPreview(true); }}/>
        <Button label="모집글 게시" onPress={() => { if (check()) setNotice('게시 기능이 아직 연결되지 않아 저장되지 않았습니다.'); }}/>
      </>}
    </ScrollView>
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background }, container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight }, back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' },
  content: { padding: semantic.space.screen, gap: semantic.space.item }, stack: { gap: primitive.space.x2 }, row: { flexDirection: 'row', gap: primitive.space.x2 }, muted: { color: semantic.color.textSecondary }, error: { color: semantic.color.error },
});



import { useState } from 'react';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { AppText, Badge, Button, Card, Input } from '../../../common/components';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { sampleMeals } from '../data/sampleMeals';

type Stage = 'detail' | 'apply';

export default function MealDetailScreen() {
  const router = useRouter();
  const { id } = useLocalSearchParams<{ id: string }>();
  const meal = sampleMeals.find((item) => item.id === id);
  const [stage, setStage] = useState<Stage>('detail');
  const [memo, setMemo] = useState('');
  const [notice, setNotice] = useState('');
  const back = () => { if (stage === 'apply') { setStage('detail'); setNotice(''); } else if (router.canGoBack()) router.back(); else router.replace('/'); };

  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
    <View style={styles.container}>
      <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={back} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong">{stage === 'detail' ? '모집글 상세' : '참여 신청'}</AppText></View>
      <ScrollView contentContainerStyle={styles.content}>
        {!meal ? <><AppText variant="section">모집글을 찾을 수 없어요</AppText><Button label="홈으로" onPress={() => router.replace('/')}/></> : stage === 'detail' ? <>
          <Badge label="모집 중" tone="accent"/>
          <AppText variant="section">{meal.title}</AppText>
          <Card><View style={styles.stack}><Detail label="일시" value={meal.time}/><Detail label="동네" value={`${meal.location} · 모집 분류`}/><Detail label="음식" value={meal.food}/><Detail label="인원" value={`${meal.participantCount} / ${meal.capacity}명 · 작성자 포함`}/></View></Card>
          <AppText>만남 장소는 참여 승인 후 확인할 수 있어요. 아직 정해지지 않았을 수도 있어요.</AppText>
          <Button label="모집자 프로필 보기" variant="secondary" onPress={() => router.push({ pathname: '/member-profile', params: { role: 'recruiter' } })}/><AppText>작성자가 승인하면 약속이 확정돼요.</AppText>
          <Button label="참여 신청하기" onPress={() => setStage('apply')}/>
          <AppText variant="caption" style={styles.muted}>검수용 모집글입니다. 실제 모집 데이터는 연결되지 않았습니다.</AppText>
        </> : <>
          <AppText variant="section">참여 신청</AppText>
          <Card><View style={styles.stack}><AppText variant="bodyStrong">{meal.title}</AppText><AppText>{meal.time} · {meal.food}</AppText><AppText>{meal.location} · 모집 분류</AppText></View></Card>
          <Input label="소개 메모 · 선택" value={memo} onChangeText={setMemo} multiline placeholder="함께 식사할 분에게 짧게 소개해 주세요."/>
          <AppText variant="caption" style={styles.muted}>메모 없이도 신청할 수 있어요. 승인 전에는 채팅할 수 없어요.</AppText>
          <Button label="참여 신청 보내기" onPress={() => setNotice('신청 기능이 아직 연결되지 않아 전송되지 않았습니다.')}/>
          {!!notice && <AppText accessibilityLiveRegion="polite" style={styles.notice}>{notice}</AppText>}
        </>}
      </ScrollView>
    </View>
  </SafeAreaView>;
}

function Detail({ label, value }: { label: string; value: string }) {
  return <View style={styles.detail}><AppText variant="label" style={styles.label}>{label}</AppText><AppText style={styles.value}>{value}</AppText></View>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight },
  back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' },
  content: { padding: semantic.space.screen, gap: semantic.space.section },
  stack: { gap: semantic.space.item },
  detail: { flexDirection: 'row', gap: semantic.space.item },
  label: { width: primitive.size.x12 },
  value: { flex: 1 },
  muted: { color: semantic.color.textSecondary },
  notice: { color: semantic.color.textSecondary },
});


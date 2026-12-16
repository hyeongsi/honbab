import { useState } from 'react';
import { ScrollView, StyleSheet, View } from 'react-native';
import { Stack, useRouter } from 'expo-router';
import { AppText, Avatar, Badge, BottomNavigation, Button, Card, Chip, Input, ScreenHeader, Tab, Tabs, Toggle, type NavigationRoute } from '../../common/components';
import { primitive, semantic } from '../../common/theme/tokens';

export default function ComponentReview() {
  const router = useRouter();
  const [selectedTab, setSelectedTab] = useState('내 모집글');
  const [selectedChip, setSelectedChip] = useState('전체');
  const [enabled, setEnabled] = useState(false);
  const [value, setValue] = useState('');
  const [route, setRoute] = useState<NavigationRoute>('home');

  return <>
    <Stack.Screen options={{ title: '공통 컴포넌트 검수', headerShown: false }} />
    <ScrollView style={styles.page} contentContainerStyle={styles.content}>
      <ScreenHeader title="공통 UI 검수" subtitle="화면 검수용 · 서비스 화면이 아닙니다" /><Button label="화면 검수 목록으로" variant="secondary" onPress={() => router.canGoBack() ? router.back() : router.replace('/screen-review')} />
      <View style={styles.section}>
        <AppText variant="section">타이포그래피</AppText>
        <AppText variant="title">우리 동네 식사 메이트</AppText>
        <AppText variant="bodyStrong">든든한 점심 같이해요!</AppText>
        <AppText>가까운 이웃과, 더 맛있는 식사를!</AppText>
        <AppText variant="caption">오늘 18:30 ~ 19:30 · 한솔동 일대</AppText>
      </View>
      <View style={styles.section}>
        <AppText variant="section">버튼과 상태</AppText>
        <Button label="모집하기" onPress={() => {}} />
        <Button label="프로필 수정" variant="secondary" onPress={() => {}} />
        <Button label="신청하기" loading />
        <Button label="신청하기" disabled />
      </View>
      <View style={styles.section}>
        <AppText variant="section">탭과 칩</AppText>
        <Tabs>{['내 모집글', '신청 관리', '승인 대기'].map(label => <Tab key={label} label={label} selected={selectedTab === label} onPress={() => setSelectedTab(label)} />)}</Tabs>
        <View style={styles.row}>{['전체', '한식', '중식', '일식', '양식'].map(label => <Chip key={label} label={label} selected={selectedChip === label} onPress={() => setSelectedChip(label)} />)}</View>
        <Chip label="선택 불가" disabled />
      </View>
      <View style={styles.section}>
        <AppText variant="section">카드와 배지</AppText>
        <Card surface="warm"><AppText variant="bodyStrong">홈 · 따뜻한 식사 함께해요</AppText><AppText variant="caption">오늘 18:30 · 한솔동</AppText></Card>
        <Card><AppText variant="bodyStrong">모집 관리 · 든든한 점심</AppText><View style={styles.row}><Badge label="모집중" tone="accent" /><Badge label="모집마감" /><Badge label="완료" tone="success" /></View></Card>
      </View>
      <View style={styles.section}>
        <AppText variant="section">입력과 토글</AppText>
        <Input label="이름" placeholder="이름을 입력하세요" value={value} onChangeText={setValue} />
        <Input label="예시 오류" value="" error="입력 내용을 확인해 주세요." />
        <View style={styles.toggle}><AppText>프로필 노출</AppText><Toggle label="프로필 노출" value={enabled} onValueChange={setEnabled} /></View>
      </View>
      <View style={styles.section}>
        <AppText variant="section">아바타와 내비게이션</AppText>
        <View style={styles.row}><Avatar size="small" /><Avatar size="medium" /><Avatar size="large" /></View>
        <BottomNavigation activeRoute={route} onNavigate={setRoute} />
      </View>
    </ScrollView>
  </>;
}
const styles = StyleSheet.create({
  page: { flex: 1, backgroundColor: semantic.color.background },
  content: { width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center', padding: primitive.space.x4, gap: primitive.space.x6, paddingBottom: primitive.space.x10 },
  section: { gap: primitive.space.x3 },
  row: { flexDirection: 'row', flexWrap: 'wrap', gap: primitive.space.x2, alignItems: 'center' },
  toggle: { flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
});

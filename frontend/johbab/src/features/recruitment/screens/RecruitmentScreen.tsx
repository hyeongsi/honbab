import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Plus } from 'lucide-react-native';
import { Alert, Image, Platform, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { AppText, BottomNavigation, Button, ScreenHeader, Tab, Tabs, type NavigationRoute } from '../../../common/components';
import { MealCard } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';

// 원본의 음식 부분을 이용한 검수용 샘플입니다. 실제 이미지 데이터와 무관합니다.
const referenceImage = require('../../../../assets/recruitment-reference.png');
const sampleMeals = [
  { id: '1', offset: 307, title: '든든한 점심 같이해요!', time: '내일 12:00 ~ 13:00', location: '한솔동 일대', food: '한식', participantCount: 2, capacity: 4, statusLabel: '모집중', statusTone: 'accent' as const },
  { id: '2', offset: 463, title: '퇴근 후 간단한 저녁', time: '오늘 19:00 ~ 20:00', location: '한솔동 일대', food: '양식 (파스타, 샐러드 등)', participantCount: 4, capacity: 4, statusLabel: '모집마감', statusTone: 'neutral' as const },
  { id: '3', offset: 611, title: '주말 브런치 같이해요', time: '토 10:30 ~ 11:30', location: '한솔동 일대', food: '브런치 (샌드위치, 샐러드 등)', participantCount: 1, capacity: 4, statusLabel: '모집중', statusTone: 'accent' as const },
];
const tabLabels = ['내 모집글', '신청 관리', '승인 대기'] as const;
type TabLabel = typeof tabLabels[number];

export default function RecruitmentScreen() {
  const router = useRouter();
  const [activeTab, setActiveTab] = useState<TabLabel>('내 모집글');
  const [message, setMessage] = useState('');
  const unavailable = () => {
    if (Platform.OS === 'web') setMessage('아직 연결되지 않은 기능입니다.');
    else Alert.alert('준비 중', '아직 연결되지 않은 기능입니다.');
  };
  const navigate = (route: NavigationRoute) => {
    if (route === 'home') router.replace('/');
    else if (route === 'matching') router.replace('/matching');
    else if (route === 'chat') router.replace('/chat');
    else if (route === 'my') router.replace('/my');
    else if (route !== 'recruitment') unavailable();
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <View style={styles.container}>
        <ScreenHeader title="식사 모집 관리" subtitle={'함께할 식사 자리를 모집하고,\n신청자를 관리할 수 있어요.'} />
        <View style={styles.tabs}>
          <Tabs>{tabLabels.map((label) => <Tab key={label} label={label} badge={label === '승인 대기' ? '1' : undefined} selected={activeTab === label} onPress={() => { setActiveTab(label); setMessage(''); }} />)}</Tabs>
        </View>
        <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
          {activeTab === '내 모집글' ? <>
            <Button label="모집하기" leadingIcon={<Plus size={component.icon.large} color={component.button.foreground}/>} onPress={unavailable} />
            <View style={styles.cards}>{sampleMeals.map(({ offset, ...meal }) =>
              <MealCard key={meal.id} {...meal} surface="management" imageContent={<Image source={referenceImage} accessible={false} style={[styles.referenceImage, { top: -offset }]} />} onPress={unavailable} onMorePress={unavailable} />
            )}</View>
            <AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 데이터입니다.</AppText>
          </> : <AppText style={styles.note}>{activeTab} 화면은 아직 연결되지 않았습니다.</AppText>}
          {!!message && <AppText accessibilityLiveRegion="polite" variant="caption" style={styles.note}>{message}</AppText>}
        </ScrollView>
        <BottomNavigation activeRoute="recruitment" onNavigate={navigate}/>
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center', backgroundColor: semantic.color.background },
  tabs: { paddingHorizontal: primitive.space.x3, borderBottomWidth: primitive.borderWidth.thin, borderBottomColor: semantic.color.borderDecorative },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x3, paddingVertical: primitive.space.x6, gap: primitive.space.x6 },
  cards: { gap: primitive.space.x2, marginHorizontal: -primitive.space.x1 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -19 },
  note: { color: semantic.color.textSecondary },
});




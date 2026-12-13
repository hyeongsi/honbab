import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Bell } from 'lucide-react-native';
import { Alert, Image, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { AppText, BottomNavigation, Chip, ScreenHeader, type NavigationRoute } from '../../../common/components';
import { MealCard, RegionSelector, SectionHeading } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';

// 원본 이미지에서 음식 영역만 보여주는 개발 검수용 샘플입니다.
const referenceImage = require('../../../../assets/home-reference.png');
const referenceOffsets: Record<string, number> = { '1': 330, '2': 476, '3': 619 };

const filters = ['전체', '한식', '중식', '일식', '양식', '카페·브런치'] as const;
const sampleMeals = [
  { id: '1', title: '저녁에 따뜻한 한식 함께해요', time: '오늘 18:30 ~ 19:30', location: '한솔동 일대', food: '한식', participantCount: 2, capacity: 4 },
  { id: '2', title: '점심에 파스타 어때요?', time: '내일 12:00 ~ 13:00', location: '한솔동 일대', food: '양식', participantCount: 1, capacity: 4 },
  { id: '3', title: '가볍게 분식 같이 먹어요!', time: '내일 18:00 ~ 19:00', location: '한솔동 일대', food: '분식', participantCount: 3, capacity: 4 },
];

function showUnavailable() {
  Alert.alert('준비 중', '이 기능은 아직 연결되지 않았습니다.');
}

export default function HomeScreen() {
  const router = useRouter();
  const [filter, setFilter] = useState<string>('전체');
  const meals = filter === '전체' ? sampleMeals : sampleMeals.filter((meal) => meal.food === filter);
  const navigate = (route: NavigationRoute) => {
    if (route === 'recruitment') router.replace('/recruitment');
    else if (route === 'matching') router.replace('/matching');
    else if (route === 'chat') router.replace('/chat');
    else if (route === 'my') router.replace('/my');
    else if (route !== 'home') showUnavailable();
  };

  return (
    <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
      <View style={styles.container}>
        <ScreenHeader title="우리 동네 식사 메이트" subtitle="가까운 이웃과, 더 맛있는 식사를!" action={
          <Pressable accessibilityRole="button" accessibilityLabel="알림" onPress={showUnavailable} style={styles.iconButton}>
            <Bell size={component.icon.large} color={semantic.color.text} strokeWidth={2} /><View style={styles.notificationDot} />
          </Pressable>
        } />
        <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
          <RegionSelector label="한솔동" onPress={showUnavailable} />
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.filters}>
            {filters.map((item) => <Chip key={item} label={item} selected={filter === item} onPress={() => setFilter(item)} />)}
          </ScrollView>
          <SectionHeading title="지금 모집 중인 식사" actionLabel="더보기" onAction={showUnavailable} />
          <View style={styles.cards}>
            {meals.length ? meals.map((meal) => <MealCard key={meal.id} {...meal} imageContent={<Image source={referenceImage} accessible={false} style={[styles.referenceImage, { top: -referenceOffsets[meal.id] }]} />} onPress={showUnavailable} />) :
              <AppText style={styles.empty}>이 조건의 예시 식사가 없습니다.</AppText>}
          </View>
          <AppText variant="caption" style={styles.sample}>화면 확인을 위한 가상 데이터입니다.</AppText>
        </ScrollView>
        <BottomNavigation activeRoute="home" onNavigate={navigate} />
      </View>
    </SafeAreaView>
  );
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center', backgroundColor: semantic.color.background },
  iconButton: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  notificationDot: { position: 'absolute', width: primitive.space.x3, height: primitive.space.x3, borderRadius: primitive.radius.pill, backgroundColor: semantic.color.primary, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.surface, top: primitive.space.x1, right: primitive.space.x1 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -20 },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x3, paddingTop: primitive.space.x3, paddingBottom: semantic.space.section, gap: semantic.space.section },
  filters: { gap: primitive.space.x2 },
  cards: { gap: semantic.space.item, marginHorizontal: -primitive.space.x1 },
  empty: { color: semantic.color.textSecondary, paddingVertical: semantic.space.section },
  sample: { color: semantic.color.textSecondary },
});







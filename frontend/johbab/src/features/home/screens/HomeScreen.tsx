import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Bell } from 'lucide-react-native';
import { Image, Pressable, ScrollView, StyleSheet, View } from 'react-native';

import { AppText, Button, Chip, ScreenHeader } from '../../../common/components';
import { MealCard, RegionSelector, SectionHeading } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { AppScreen } from '../../../common/components/AppScreen';
import { usePreviewNotice } from '../../../common/components/usePreviewNotice';
import { DataState } from '../../../common/components/DataState';
import { sampleMeals } from '../../recruitment/data/sampleMeals';
import { usePreviewRegion } from '../context/PreviewRegionContext';

// 원본 이미지에서 음식 영역만 보여주는 개발 검수용 샘플입니다.
const referenceImage = require('../../../../assets/home-reference.png');
const referenceOffsets: Record<string, number> = { '1': 330, '2': 476, '3': 619 };

const filters = ['전체', '한식', '중식', '일식', '양식', '카페·브런치'] as const;
export default function HomeScreen() {
  const router = useRouter();
  const { message, setMessage, unavailable } = usePreviewNotice();
  const [filter, setFilter] = useState<string>('전체');
  const { region } = usePreviewRegion();
  const meals = sampleMeals.filter((meal) => meal.location.startsWith(region) && (filter === '전체' || meal.food === filter));

  return (
    <AppScreen activeRoute="home" notice={message} onDismissNotice={() => setMessage('')}>
        <ScreenHeader title="우리 동네 식사 메이트" subtitle="가까운 이웃과, 더 맛있는 식사를!" action={
          <Pressable accessibilityRole="button" accessibilityLabel="알림" onPress={unavailable} style={styles.iconButton}>
            <Bell size={component.icon.large} color={semantic.color.text} strokeWidth={2} /><View style={styles.notificationDot} />
          </Pressable>
        } />
        <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
          <Button label="화면 검수 목록" variant="secondary" onPress={() => router.push('/screen-review')} />
          <RegionSelector label={region} onPress={() => router.push('/explore-region')} />
          <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.filters}>
            {filters.map((item) => <Chip key={item} label={item} selected={filter === item} onPress={() => setFilter(item)} />)}
          </ScrollView>
          <SectionHeading title="지금 모집 중인 식사" actionLabel="더보기" onAction={unavailable} />
          <View style={styles.cards}>
            {meals.length ? meals.map((meal) => <MealCard key={meal.id} {...meal} imageContent={<Image source={referenceImage} accessible={false} style={[styles.referenceImage, { top: -referenceOffsets[meal.id] }]} />} onPress={() => router.push({ pathname: '/meal/[id]', params: { id: meal.id } })} />) :
              <DataState state="empty" title="이 조건의 식사가 없어요" description="이 동네에서 함께 먹을 식사를 직접 모집해 보세요." actionLabel="직접 모집하기" onAction={() => router.push('/recruitment-write')}/>}
          </View>
          <AppText variant="caption" style={styles.sample}>화면 확인을 위한 가상 데이터입니다.</AppText>
        </ScrollView></AppScreen>
  );
}

const styles = StyleSheet.create({

  iconButton: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  notificationDot: { position: 'absolute', width: primitive.space.x3, height: primitive.space.x3, borderRadius: primitive.radius.pill, backgroundColor: semantic.color.primary, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.surface, top: primitive.space.x1, right: primitive.space.x1 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -20 },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x3, paddingTop: primitive.space.x3, paddingBottom: semantic.space.section, gap: semantic.space.section },
  filters: { gap: primitive.space.x2 },
  cards: { gap: semantic.space.item, marginHorizontal: -primitive.space.x1 },

  sample: { color: semantic.color.textSecondary },
});

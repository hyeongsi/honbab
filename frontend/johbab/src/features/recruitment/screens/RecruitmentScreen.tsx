import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Plus } from 'lucide-react-native';
import { Image, ScrollView, StyleSheet, View } from 'react-native';

import { AppText, Badge, Button, Card, ScreenHeader, Tab, Tabs } from '../../../common/components';
import { MealCard } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { AppScreen } from '../../../common/components/AppScreen';
import { usePreviewNotice } from '../../../common/components/usePreviewNotice';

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
  const { message, setMessage } = usePreviewNotice();
  const manage = (title: string) => router.push({ pathname: '/recruitment-manage', params: { title } });

  return (
    <AppScreen activeRoute="recruitment" notice={message} onDismissNotice={() => setMessage('')}>
        <ScreenHeader title="식사 모집 관리" subtitle={'함께할 식사 자리를 모집하고,\n신청자를 관리할 수 있어요.'} />
        <View style={styles.tabs}>
          <Tabs>{tabLabels.map((label) => <Tab key={label} label={label} badge={label === '승인 대기' ? '1' : undefined} selected={activeTab === label} onPress={() => { setActiveTab(label); setMessage(''); }} />)}</Tabs>
        </View>
        <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
          {activeTab === '내 모집글' ? <>
            <Button label="모집하기" leadingIcon={<Plus size={component.icon.large} color={component.button.foreground}/>} onPress={() => router.push('/recruitment-write')} />
            <View style={styles.cards}>{sampleMeals.map(({ offset, ...meal }) =>
              <MealCard key={meal.id} {...meal} surface="management" imageContent={<Image source={referenceImage} accessible={false} style={[styles.referenceImage, { top: -offset }]} />} onPress={() => manage(meal.title)} onMorePress={() => manage(meal.title)} />
            )}</View>
            <AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 데이터입니다.</AppText>
          </> : activeTab === '승인 대기' ? <><AppText variant="bodyStrong">승인할 신청 · 예시</AppText><Card><Badge label="승인 대기" tone="accent"/><AppText variant="bodyStrong">신청자 B</AppText><AppText>든든한 점심 같이해요!</AppText></Card><Button label="신청자 관리" onPress={() => manage('든든한 점심 같이해요!')}/><AppText variant="caption" style={styles.note}>검수용 가상 신청입니다.</AppText></> : <><AppText variant="bodyStrong">내 신청</AppText><Card><Badge label="승인 대기" tone="accent"/><AppText variant="bodyStrong">저녁에 따뜻한 한식 함께해요</AppText><AppText>작성자의 승인을 기다리는 예시입니다.</AppText></Card><Button label="신청 내역 확인" onPress={() => router.push('/application-detail')}/><AppText variant="caption" style={styles.note}>실제 신청 내역은 연결되지 않았습니다.</AppText></>}
          
        </ScrollView></AppScreen>
  );
}

const styles = StyleSheet.create({

  tabs: { paddingHorizontal: primitive.space.x3, borderBottomWidth: primitive.borderWidth.thin, borderBottomColor: semantic.color.borderDecorative },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x3, paddingVertical: primitive.space.x6, gap: primitive.space.x6 },
  cards: { gap: primitive.space.x2, marginHorizontal: -primitive.space.x1 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -19 },
  note: { color: semantic.color.textSecondary },
});

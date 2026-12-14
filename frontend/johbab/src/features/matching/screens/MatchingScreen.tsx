import { RotateCw, SlidersHorizontal } from 'lucide-react-native';
import { useRouter } from 'expo-router';
import { Image, Pressable, ScrollView, StyleSheet, View } from 'react-native';

import { AppText, Button, ScreenHeader } from '../../../common/components';
import { ProfileCard, ProposalSummary } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { AppScreen } from '../../../common/components/AppScreen';
import { usePreviewNotice } from '../../../common/components/usePreviewNotice';

// 원본 이미지에서 사진 영역만 사용한 검수용 가상 데이터입니다.
const referenceImage = require('../../../../assets/matching-reference.png');

export default function MatchingScreen() {
  const router = useRouter();
  const { message, setMessage, unavailable } = usePreviewNotice();

  return <AppScreen activeRoute="matching" notice={message} onDismissNotice={() => setMessage('')}>
      <ScreenHeader title="식사 메이트 매칭" subtitle={'우리 동네에서\n함께 식사할 이웃을 만나보세요.'} action={<Pressable accessibilityRole="button" accessibilityLabel="매칭 설정" onPress={unavailable} style={styles.iconButton}><SlidersHorizontal size={component.icon.large} color={semantic.color.text}/></Pressable>}/>
      <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
        <View style={styles.profileArea}>
          <ProfileCard variant="matching" name="지우님" badge="프로필 공개 중" description={'동네에서 가볍게 밥 같이 먹을 분 찾아요!\n편한 분위기 좋아해요. ☺'} imageContent={<Image source={referenceImage} accessible={false} style={styles.profileReference}/>}/>
          <ProposalSummary food="한식 (찌개, 백반 등)" time="오늘 18:30 ~ 19:30" location="우리 동네 식당" caption="든든한 한식 같이 먹어요!" imageContent={<Image source={referenceImage} accessible={false} style={styles.foodReference}/>}/>
        </View>
        <View style={styles.actions}>
          <View style={styles.buttons}><Button label="넘어가기" variant="secondary" onPress={unavailable} style={styles.skip}/><Button label="함께 식사 신청하기" labelStyle={styles.applyLabel} onPress={() => router.push('/proposal-write')} style={styles.apply}/></View>
          <Pressable accessibilityRole="button" onPress={unavailable} style={styles.other}><RotateCw size={component.icon.medium} color={semantic.color.text}/><AppText>다른 분 보기</AppText></Pressable>
        </View>
        <Button label="받은·보낸 제안 보기" variant="secondary" onPress={() => router.push('/offers')}/><AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 프로필과 제안입니다.</AppText>
        
      </ScrollView></AppScreen>;
}

const styles = StyleSheet.create({

  iconButton: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x3, paddingTop: primitive.space.x6, paddingBottom: primitive.space.x6, gap: primitive.space.x6 },
  profileArea: { gap: primitive.space.x2 },
  profileReference: { position: 'absolute', width: 345, height: 844, left: -24, top: -189 },
  foodReference: { position: 'absolute', width: 345, height: 844, left: -32, top: -452 },
  actions: { gap: primitive.space.x2 },
  buttons: { flexDirection: 'row', gap: primitive.space.x2 },
  skip: { flex: 2 },
  apply: { flex: 3, paddingHorizontal: primitive.space.x2 },
  applyLabel: { fontSize: primitive.fontSize.md, lineHeight: primitive.lineHeight.md },
  other: { minHeight: semantic.layout.touchTargetMin, flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: primitive.space.x2 },
  note: { color: semantic.color.textSecondary },
});

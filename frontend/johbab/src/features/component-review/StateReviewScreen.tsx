import { useState } from 'react';
import { useRouter } from 'expo-router';
import { ScrollView, StyleSheet, View } from 'react-native';
import { AppText, Button, Chip, Tab, Tabs } from '../../common/components';
import { Subscreen } from '../../common/components/Subscreen';
import { primitive, semantic } from '../../common/theme/tokens';
import { RecruitmentStateView, type RecruitmentAction, type RecruitmentState } from '../recruitment/screens/RecruitmentStateView';
import { OfferStateView, type OfferAction, type OfferState } from '../matching/screens/OfferStateView';
import { LocationStateView, type LocationAction, type LocationState } from '../home/screens/LocationStateView';
import { ConversationStateView, type ConversationAction, type ConversationState } from '../chat/screens/ConversationStateView';

const recruitment: { value: RecruitmentState; label: string }[] = [
  { value: 'closed', label: '모집 마감' }, { value: 'expired', label: '신청 만료' }, { value: 'owner-expired', label: '작성자 만료' },
  { value: 'vacancy', label: '빈자리' }, { value: 'reopened', label: '모집 재개' }, { value: 'conflict', label: '내 시간 충돌' }, { value: 'owner-conflict', label: '승인 불가' },
  { value: 'loading', label: '로딩' }, { value: 'error', label: '조회 오류' }, { value: 'sending', label: '신청 처리' }, { value: 'unknown', label: '결과 불명확' }, { value: 'not-received', label: '미접수' },
];
const offers: { value: OfferState; label: string }[] = [{ value: 'expired', label: '제안 만료' }, { value: 'conflict', label: '제안 충돌' }, { value: 'empty', label: '후보 없음' }, { value: 'unknown', label: '제안 불명확' }, { value: 'rejected', label: '제안 거절' }];
const locations: { value: LocationState; label: string }[] = [{ value: 'unregistered', label: '위치 미등록' }, { value: 'no-main', label: '주 지역 없음' }, { value: 'expired', label: '주 지역 만료' }, { value: 'verify', label: '주 지역 확인' }, { value: 'failed-with-main', label: '확인 실패·등록' }, { value: 'failed-no-main', label: '확인 실패·미등록' }, { value: 'current-check', label: '현재 위치 확인' }, { value: 'current-failed', label: '현재 위치 실패' }, { value: 'success', label: '확인 성공' }];
const example = { title: '내일 점심, 한식 같이 먹어요', time: '내일 12:10 ~ 13:10', food: '한식', area: '한솔동', applicant: '신청자 B', memo: '가볍게 함께 식사해요.', existingTime: '내일 12:00 ~ 13:00' };
const conversations: { value: ConversationState; label: string }[] = [{ value: 'active', label: '대화 중' }, { value: 'cancelled-group', label: '그룹 취소' }, { value: 'cancelled-direct', label: '1:1 취소' }, { value: 'blocked-direct', label: '1:1 차단' }, { value: 'cancelled-all', label: '전체 취소' }, { value: 'change-pending', label: '변경 대기' }, { value: 'change-applied', label: '변경 적용' }, { value: 'loading', label: '대화 로딩' }, { value: 'error', label: '대화 오류' }];
type Group = '모집' | '제안' | '위치' | '채팅';
export default function StateReviewScreen() {
  const router = useRouter();
  const [group, setGroup] = useState<Group>('모집');
  const [recruitmentState, setRecruitmentState] = useState<RecruitmentState>('closed');
  const [offerState, setOfferState] = useState<OfferState>('expired');
  const [locationState, setLocationState] = useState<LocationState>('unregistered');
  const [conversationState, setConversationState] = useState<ConversationState>('active');
  const [input, setInput] = useState('');
  const [lastAction, setLastAction] = useState<RecruitmentAction | OfferAction | LocationAction | ConversationAction | null>(null);
  if (!__DEV__) return null;
  return <Subscreen title="화면 상태 검수">
    <AppText variant="caption" style={styles.note}>개발 검수용 가상 상태입니다. 실제 요청이나 상태 변경은 발생하지 않습니다.</AppText>
    <Tabs>{(['모집', '제안', '위치', '채팅'] as const).map((item) => <Tab key={item} label={item} selected={group === item} onPress={() => { setGroup(item); setLastAction(null); }}/>)}</Tabs>
    {group === '모집' ? <><ScrollView horizontal showsHorizontalScrollIndicator={false}><View style={styles.filters}>{recruitment.map(({ value, label }) => <Chip key={value} label={label} selected={recruitmentState === value} onPress={() => { setRecruitmentState(value); setLastAction(null); }}/>)}</View></ScrollView><RecruitmentStateView state={recruitmentState} data={example} onAction={setLastAction}/></> : group === '제안' ? <><ScrollView horizontal showsHorizontalScrollIndicator={false}><View style={styles.filters}>{offers.map(({ value, label }) => <Chip key={value} label={label} selected={offerState === value} onPress={() => { setOfferState(value); setLastAction(null); }}/>)}</View></ScrollView><OfferStateView state={offerState} data={{ time: '내일 12:30 ~ 13:30', food: '일식', area: '한솔동', meeting: '역 출구 앞', existingTime: '내일 12:10 ~ 13:10' }} onAction={setLastAction}/></> : group === '위치' ? <><ScrollView horizontal showsHorizontalScrollIndicator={false}><View style={styles.filters}>{locations.map(({ value, label }) => <Chip key={value} label={label} selected={locationState === value} onPress={() => { setLocationState(value); setLastAction(null); }}/>)}</View></ScrollView><LocationStateView state={locationState} candidate="한솔동" onAction={setLastAction}/></> : <><ScrollView horizontal showsHorizontalScrollIndicator={false}><View style={styles.filters}>{conversations.map(({ value, label }) => <Chip key={value} label={label} selected={conversationState === value} onPress={() => { setConversationState(value); setLastAction(null); }}/>)}</View></ScrollView><ConversationStateView state={conversationState} title="오늘 저녁 식사" message="반가워요. 약속한 장소에서 만나요." input={input} onInputChange={setInput} onAction={setLastAction}/><Button label="실제 채팅 화면에서 검수" variant="secondary" onPress={() => router.push({ pathname: '/conversation/[id]', params: { id: 'review', reviewState: conversationState } })}/></>}
    {!!lastAction && <AppText accessibilityLiveRegion="polite" variant="caption" style={styles.note}>선택된 동작: {lastAction} · 실제 연동 없음</AppText>}
  </Subscreen>;
}
const styles = StyleSheet.create({ filters: { flexDirection: 'row', gap: primitive.space.x2 }, note: { color: semantic.color.textSecondary } });


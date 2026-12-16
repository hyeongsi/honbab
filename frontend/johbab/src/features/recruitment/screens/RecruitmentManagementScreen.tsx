import { useState } from 'react';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { managedMeals } from '../data/managedMeals';

export default function RecruitmentManagementScreen() {
  const router = useRouter();
  const { id } = useLocalSearchParams<{ id?: string }>();
  const meal = managedMeals.find((item) => item.id === (id ?? '1'));
  const closed = meal ? meal.participantCount >= meal.capacity : true;
  const [dialog, setDialog] = useState<'approve' | 'reject' | null>(null);
  const [message, setMessage] = useState('');
  return <Subscreen title="모집 관리">
    <AppText variant="section">{meal?.title || '모집 정보를 찾을 수 없어요'}</AppText>
    {!meal ? <Button label="모집 목록으로" onPress={() => router.replace('/recruitment')}/> : <>
    {closed ? <><Badge label="모집 마감" tone="neutral"/><AppText>정원이 차서 대기 신청은 종료됐어요.</AppText></> : <><AppText variant="bodyStrong">승인할 신청 · 1건</AppText>
    <Card><Badge label="승인 대기" tone="accent"/><AppText variant="bodyStrong">신청자 B · 예시</AppText><AppText>승인하면 이 참여자의 약속이 확정되고 함께 채팅할 수 있어요.</AppText></Card>
    </>}<Button label="정원 변경" variant="secondary" onPress={() => router.push({ pathname: '/recruitment-actions', params: { mode: 'capacity' } })}/><Button label="모집과 약속 취소" variant="secondary" onPress={() => router.push({ pathname: '/recruitment-actions', params: { mode: 'cancel' } })}/><Button label="식사 조건 변경" variant="secondary" onPress={() => router.push('/change-terms')}/><Button label="만남 장소 관리" variant="secondary" onPress={() => router.push('/meeting-place')}/>{!closed && <><Button label="신청자 프로필 보기" variant="secondary" onPress={() => router.push({ pathname: '/member-profile', params: { role: 'applicant' } })}/><Button label="참여 승인" onPress={() => { setMessage(''); setDialog('approve'); }}/>
    <Button label="신청 거절" variant="secondary" onPress={() => { setMessage(''); setDialog('reject'); }}/>
    </>}{!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{message}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>가상 신청자입니다. 승인과 거절은 실제 서버에 연결되지 않았습니다.</AppText>
    </>}<ConfirmDialog visible={dialog !== null} title={dialog === 'approve' ? '참여를 승인할까요?' : '신청을 거절할까요?'} confirmLabel={dialog === 'approve' ? '승인 확인' : '거절 확인'} onCancel={() => setDialog(null)} onConfirm={() => { setDialog(null); setMessage('처리 기능이 아직 연결되지 않아 변경되지 않았습니다.'); }}>
      {dialog === 'approve' ? '승인하면 해당 참여자의 약속이 확정돼요. 실제 처리 전 최신 상태를 확인해야 해요.' : '신청을 거절해요. 신청자에게 거절 결과가 표시돼요.'}
    </ConfirmDialog>
  </Subscreen>;
}





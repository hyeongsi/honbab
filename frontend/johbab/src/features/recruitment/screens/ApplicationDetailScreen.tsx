import { useState } from 'react';
import { useRouter } from 'expo-router';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function ApplicationDetailScreen() {
  const router = useRouter();
  const [confirm, setConfirm] = useState(false);
  const [message, setMessage] = useState('');
  return <Subscreen title="참여 신청 내역">
    <Badge label="승인 대기" tone="accent"/>
    <AppText variant="section">참여 신청 내역</AppText>
    <AppText>작성자의 승인을 기다리는 가상 예시입니다.</AppText>
    <Card><AppText variant="bodyStrong">저녁에 따뜻한 한식 함께해요</AppText><AppText>오늘 18:30 ~ 19:30 · 한식</AppText><AppText>한솔동 일대 · 모집 분류</AppText></Card>
    <AppText>만남 장소는 참여 승인 후 확인할 수 있어요. 식사 시작 시각까지 승인되지 않으면 신청이 만료돼요.</AppText>
    <AppText>승인 후 해당 약속의 채팅이 열려요.</AppText>
    <Button label="변경된 조건 확인 · 예시" variant="secondary" onPress={() => router.push('/application-changes')}/><Button label="신청 취소" variant="secondary" onPress={() => { setMessage(''); setConfirm(true); }}/>
    {!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{message}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>실제 신청 내역 조회와 취소는 아직 연결되지 않았습니다.</AppText>
    <ConfirmDialog visible={confirm} title="신청을 취소할까요?" confirmLabel="신청 취소" onCancel={() => setConfirm(false)} onConfirm={() => { setConfirm(false); setMessage('취소 기능이 연결되지 않아 신청 상태는 변경되지 않았습니다.'); }}>참여 신청을 취소해요.</ConfirmDialog>
  </Subscreen>;
}


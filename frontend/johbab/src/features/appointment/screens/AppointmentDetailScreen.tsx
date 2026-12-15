import { useState } from 'react';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { sampleChats } from '../../chat/data/sampleChats';

export default function AppointmentDetailScreen() {
  const router = useRouter();
  const { id, title } = useLocalSearchParams<{ id?: string; title?: string }>();
  const chat = sampleChats.find((item) => item.id === id);
  const [confirm, setConfirm] = useState(false);
  const [message, setMessage] = useState('');
  return <Subscreen title="확정 약속">
    <Badge label="확정 약속 · 예시" tone="success"/>
    <AppText variant="section">{chat?.title || title || '식사 약속'}</AppText>
    <Card><AppText variant="bodyStrong">식사 조건</AppText><AppText>일시 · {chat?.appointmentTime || '상세 시간 정보 없음'}</AppText><AppText>음식 · {chat?.food || '정보 없음'}</AppText><AppText>만남 장소 · 아직 정해지지 않았어요</AppText><AppText>참여자 · 예시 참여자</AppText></Card>
    <AppText>만남 장소가 정해지지 않아도 약속은 유지돼요. 확정된 참여자는 해당 약속의 채팅에서 대화할 수 있어요.</AppText>
    <Button label="조건 변경 제안 보기 · 예시" variant="secondary" onPress={() => router.push('/change-response')}/><Button label="약속 취소" variant="secondary" onPress={() => { setMessage(''); setConfirm(true); }}/>
    {!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{message}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 약속입니다. 실제 약속 조회·취소·권한은 연결되지 않았습니다.</AppText>
    <ConfirmDialog visible={confirm} title="약속을 취소할까요?" confirmLabel="취소 확인" onCancel={() => setConfirm(false)} onConfirm={() => { setConfirm(false); setMessage('취소 기능이 연결되지 않아 약속 상태는 변경되지 않았습니다.'); }}>취소 후에는 취소 시점 이전의 대화만 읽을 수 있어요.</ConfirmDialog>
  </Subscreen>;
}


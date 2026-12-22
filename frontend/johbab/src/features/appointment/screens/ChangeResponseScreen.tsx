import { useState } from 'react';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { useLocalSearchParams } from 'expo-router';
import { useChatSession } from '../../chat/realtime/ChatSessionContext';
import { LiveOfferChangeResponse } from './LiveOfferChangeResponse';

export default function ChangeResponseScreen() {
  const { source, changeId } = useLocalSearchParams<{ source?: string; changeId?: string }>();
  const session = useChatSession();
  if (source === 'offer') {
    if (!session || !changeId || !/^[1-9]\d*$/.test(changeId)) return <Subscreen title="변경 제안 확인"><AppText>로그인과 변경 제안 정보를 확인해 주세요.</AppText></Subscreen>;
    return <LiveOfferChangeResponse key={`${session.accountId}:${session.apiBaseUrl}:${changeId}`} session={session} changeId={changeId}/>;
  }
  return <PreviewChangeResponseScreen/>;
}
function PreviewChangeResponseScreen() {
  const [reject, setReject] = useState(false);
  const [notice, setNotice] = useState('');
  const unavailable = () => setNotice('변경 응답 기능이 연결되지 않아 처리되지 않았습니다.');
  return <Subscreen title="변경 제안 확인">
    <Badge label="변경 제안 · 미확정" tone="accent"/>
    <AppText variant="section">식사 조건 변경을 확인해 주세요</AppText>
    <Card><AppText variant="bodyStrong">현재 약속 · 예시</AppText><AppText>오늘 18:30 ~ 19:30 · 한식</AppText></Card>
    <Card><AppText variant="bodyStrong">변경 제안 · 예시</AppText><AppText>오늘 19:00 ~ 20:00 · 한식</AppText></Card>
    <AppText>거절하거나 응답 마감까지 답하지 않으면 참여가 취소될 수 있어요. 모든 확정 참여자가 동의하기 전까지 기존 조건이 유지돼요.</AppText>
    <Button label="변경에 동의" onPress={unavailable}/>
    <Button label="변경 거절" variant="secondary" onPress={() => { setNotice(''); setReject(true); }}/>
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 예시입니다. 응답 기한과 실제 변경 제안은 연결되지 않았습니다.</AppText>
    <ConfirmDialog visible={reject} title="변경을 거절할까요?" confirmLabel="거절하고 참여 취소" onCancel={() => setReject(false)} onConfirm={() => { setReject(false); unavailable(); }}>거절하면 이 약속 참여가 취소돼요. 취소 전 대화는 읽을 수 있어요.</ConfirmDialog>
  </Subscreen>;
}

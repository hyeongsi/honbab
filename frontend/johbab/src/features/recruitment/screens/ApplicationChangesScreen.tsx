import { useState } from 'react';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function ApplicationChangesScreen() {
  const [confirm, setConfirm] = useState(false);
  const [notice, setNotice] = useState('');
  const unavailable = () => setNotice('신청 처리 기능이 연결되지 않아 변경되지 않았습니다.');
  return <Subscreen title="변경 조건 확인">
    <Badge label="변경 조건 확인 필요 · 예시" tone="accent"/>
    <AppText variant="section">신청한 식사 조건이 바뀌었어요</AppText>
    <Card><AppText variant="bodyStrong">신청 당시</AppText><AppText>오늘 18:30 ~ 19:30 · 한식</AppText></Card>
    <Card><AppText variant="bodyStrong">현재 조건</AppText><AppText>오늘 19:00 ~ 20:00 · 한식</AppText></Card>
    <AppText>최신 조건을 확인한 뒤 신청을 유지하거나 취소할 수 있어요. 작성자는 확인이 필요한 신청을 확인 완료 전 승인할 수 없어요.</AppText>
    <Button label="확인하고 신청 유지" onPress={unavailable}/><Button label="신청 취소" variant="secondary" onPress={() => { setNotice(''); setConfirm(true); }}/>
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>가상 조건 비교입니다. 실제 신청과 변경 조건은 조회하지 않습니다.</AppText>
    <ConfirmDialog visible={confirm} title="신청을 취소할까요?" confirmLabel="신청 취소" onCancel={() => setConfirm(false)} onConfirm={() => { setConfirm(false); unavailable(); }}>변경된 조건을 확인한 신청을 취소해요.</ConfirmDialog>
  </Subscreen>;
}

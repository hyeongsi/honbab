import { useState } from 'react';
import { useLocalSearchParams } from 'expo-router';
import { AppText, Button, Card, Chip, Input } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function RecruitmentActionsScreen() {
  const { mode } = useLocalSearchParams<{ mode?: string }>();
  const cancel = mode === 'cancel';
  const [capacity, setCapacity] = useState(4);
  const [reason, setReason] = useState('');
  const [confirm, setConfirm] = useState(false);
  const [notice, setNotice] = useState('');
  const openConfirm = () => { setNotice(''); setConfirm(true); };
  const title = cancel ? '모집과 약속 취소' : '모집 정원 변경';
  return <Subscreen title={title}>
    <AppText variant="section">{title}</AppText>
    {cancel ? <>
      <AppText>확정 참여자의 약속이 취소되고 대기 신청도 종료돼요. 양쪽에 취소 사실을 알려요.</AppText>
      <Input label="취소 사유 · 선택" value={reason} onChangeText={setReason} multiline/>
      <AppText variant="caption">사유는 취소 당시 확정 참여자에게 약속 내에서만 보여요. 승인 대기자와 외부 알림에는 표시하지 않아요.</AppText>
      <Button label="모집과 약속 취소" variant="secondary" onPress={openConfirm}/>
    </> : <>
      <Card><AppText>현재 확정 · 2명 · 작성자 포함</AppText><AppText>현재 정원 · 총 4명</AppText></Card>
      <AppText variant="label">총인원 · 작성자 포함</AppText>
      {[2, 3, 4].map((n) => <Chip key={n} label={`${n}명`} selected={capacity === n} onPress={() => { setCapacity(n); setNotice(''); }}/>) }
      <AppText>확정 인원보다 적게 설정할 수 없어요. 정원을 확정 인원과 같게 줄이면 모집이 마감되고 대기 신청은 종료돼요.</AppText>
      <AppText>정원을 변경하면 확정 참여자에게 변경 사실과 새 정원을 알려요.</AppText>
      <Button label="정원 변경 확인" onPress={openConfirm}/>
    </>}
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 예시입니다. 실제 저장, 취소와 알림은 연결되지 않았습니다.</AppText>
    <ConfirmDialog visible={confirm} title={cancel ? '모집과 약속을 취소할까요?' : `정원을 ${capacity}명으로 변경할까요?`} confirmLabel={cancel ? '전체 취소' : '변경 확인'} onCancel={() => setConfirm(false)} onConfirm={() => { setConfirm(false); setNotice('처리 기능이 연결되지 않아 변경되지 않았습니다.'); }}>
      {cancel ? '확정 참여자의 약속이 취소되고 대기 신청도 종료돼요.' : capacity === 2 ? '정원이 확정 인원과 같아져 모집이 마감되고 대기 신청이 종료돼요.' : '변경 사실과 새 정원을 확정 참여자에게 알려요.'}
    </ConfirmDialog>
  </Subscreen>;
}

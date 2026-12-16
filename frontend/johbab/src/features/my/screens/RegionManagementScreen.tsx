import { useState } from 'react';
import { useRouter } from 'expo-router';
import { AppText, Badge, Button, Card, Input } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

type Stage = 'list' | 'change' | 'verify';

export default function RegionManagementScreen() {
  const router = useRouter();
  const [stage, setStage] = useState<Stage>('list');
  const [candidate, setCandidate] = useState('');
  const [message, setMessage] = useState('');
  const back = () => {
    if (stage === 'verify') { setStage('change'); setMessage(''); }
    else if (stage === 'change') { setStage('list'); setMessage(''); }
    else if (router.canGoBack()) router.back(); else router.replace('/my');
  };
  return <Subscreen title={stage === 'list' ? '등록 동네' : stage === 'change' ? '주 활동 지역 변경' : '주 지역 확인'} onBack={back}>
    {stage === 'list' ? <>
      <AppText variant="section">등록한 동네</AppText>
      <Card><Badge label="주 활동 지역 · 예시" tone="accent"/><AppText variant="bodyStrong">한솔동</AppText><AppText variant="caption">위치 확인 유효 상태는 실제 연결 후 표시됩니다.</AppText></Card>
      <Card><AppText variant="bodyStrong">새빛동</AppText><AppText variant="caption">보조 지역 · 예시</AppText></Card>
      <AppText>읍·면·동 단위로 최대 3곳을 등록할 수 있어요. 주 활동 지역은 해당 동네에 있을 때 확인해요.</AppText>
      <Button label="주 활동 지역 변경" onPress={() => setStage('change')}/>
      <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>위 동네는 검수용 예시입니다. 실제 등록 정보가 아닙니다.</AppText>
    </> : stage === 'change' ? <>
      <AppText variant="section">주 활동 지역 선택</AppText>
      <Input label="확인할 동네" value={candidate} onChangeText={(value) => { setCandidate(value); setMessage(''); }} placeholder="읍·면·동 입력"/>
      <AppText>새 주 지역은 해당 동네에서 위치 확인이 필요해요. 확인 전에는 기존 주 지역과 유효 기간이 유지돼요.</AppText>
      {!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.error }}>{message}</AppText>}
      <Button label="위치 확인 단계 보기" onPress={() => { if (!candidate.trim()) { setMessage('확인할 동네를 입력해 주세요.'); return; } setStage('verify'); }}/>
    </> : <>
      <AppText variant="section">주 지역 확인</AppText>
      <Card><AppText variant="bodyStrong">확인할 동네 · {candidate.trim()}</AppText></Card>
      <AppText>해당 동네에 있을 때 위치 접근을 허용하고 확인해요. 위치 권한 거부나 확인 실패 시 변경되지 않아요.</AppText>
      <Button label="기기 위치 확인" disabled/>
      <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>위치 확인과 지역 저장은 아직 연결되지 않았습니다. 기존 지역은 변경되지 않습니다.</AppText>
    </>}
  </Subscreen>;
}

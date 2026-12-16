import { useState } from 'react';
import { useRouter } from 'expo-router';
import { AppText, Badge, Button, Card } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { usePreviewRegion } from '../context/PreviewRegionContext';

export default function ExploreRegionScreen() {
  const router = useRouter();
  const [message, setMessage] = useState('');
  const { region, selectRegion } = usePreviewRegion();
  const select = (value: '한솔동' | '새빛동') => { selectRegion(value); router.replace('/'); };
  return <Subscreen title="탐색 동네">
    <AppText variant="section">식사할 동네 선택</AppText>
    <AppText>등록한 주 활동 지역을 기본으로 사용하고, 보조 지역이나 현재 위치로도 탐색할 수 있어요.</AppText>
    <Card><Badge label="주 활동 지역 · 예시" tone="accent"/><AppText variant="bodyStrong">한솔동{region === '한솔동' ? ' · 선택됨' : ''}</AppText><AppText variant="caption">확인 유효 상태는 실제 데이터 연결 후 표시됩니다.</AppText><Button label="한솔동으로 탐색" variant="secondary" onPress={() => select('한솔동')}/></Card>
    <Card><AppText variant="bodyStrong">새빛동{region === '새빛동' ? ' · 선택됨' : ''}</AppText><AppText variant="caption">보조 지역 · 예시</AppText><Button label="새빛동으로 탐색" variant="secondary" onPress={() => select('새빛동')}/></Card>
    <Button label="등록한 동네 관리" variant="secondary" onPress={() => router.push('/region-management')}/>
    <Button label="현재 위치로 탐색" variant="secondary" onPress={() => setMessage('현재 위치 확인은 아직 연결되지 않았습니다. 위치를 요청하거나 저장하지 않았습니다.')}/>
    {!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{message}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>동네 목록과 선택은 검수용입니다. 선택한 동네는 앱을 종료하면 유지되지 않으며 실제 등록 정보를 조회하거나 저장하지 않습니다.</AppText>
  </Subscreen>;
}

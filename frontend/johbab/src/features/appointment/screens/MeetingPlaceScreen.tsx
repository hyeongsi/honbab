import { useState } from 'react';
import { AppText, Button, Card, Input } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function MeetingPlaceScreen() {
  const [place, setPlace] = useState('');
  const [notice, setNotice] = useState('');
  return <Subscreen title="만남 장소 관리">
    <AppText variant="section">만남 장소 관리</AppText>
    <Card><AppText variant="bodyStrong">현재 만남 장소</AppText><AppText>아직 정해지지 않았어요 · 예시</AppText></Card>
    <Input label="만남 장소" value={place} onChangeText={(value) => { setPlace(value); setNotice(''); }} placeholder="만남 장소를 입력해 주세요"/>
    <AppText>장소는 승인된 참여자에게만 공개돼요. 장소가 정해지지 않아도 약속은 유지돼요.</AppText>
    <AppText>확정 참여자에게 장소 변경 사실을 알리고, 최신 약속 정보에서 확인할 수 있어요.</AppText>
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <Button label="장소 저장" onPress={() => setNotice(place.trim() ? '장소 저장 기능이 연결되지 않아 변경되지 않았습니다.' : '만남 장소를 입력해 주세요.')}/>
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 화면입니다. 실제 약속 조회, 장소 저장과 알림은 연결되지 않았습니다.</AppText>
  </Subscreen>;
}

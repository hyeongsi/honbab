import { useRouter } from 'expo-router';
import { AppText, Button } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function ReportTargetScreen() {
  const router = useRouter();
  const select = (target: string) => router.push({ pathname: '/report', params: { target } });
  return <Subscreen title="신고 대상 선택">
    <AppText variant="section">신고할 참여자를 선택해 주세요</AppText>
    <AppText>한 번에 한 사람씩 신고해요.</AppText>
    <AppText variant="bodyStrong">현재 참여자 · 예시</AppText>
    <Button label="모집자 A · 현재 참여" variant="secondary" onPress={() => select('모집자 A')}/>
    <Button label="참여자 D · 현재 참여" variant="secondary" onPress={() => select('참여자 D')}/>
    <AppText variant="bodyStrong">참여 취소 · 예시</AppText>
    <Button label="참여자 C · 참여 취소" variant="secondary" onPress={() => select('참여자 C')}/>
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>이름은 신고 대상 선택을 위한 정보이며 취소자의 프로필 상세를 열지 않아요. 예시 참여자이며 실제 참여 상태와 신고 기한은 조회하지 않습니다.</AppText>
  </Subscreen>;
}

import { useLocalSearchParams, useRouter } from 'expo-router';
import { AppText, Avatar, Badge, Button, Card } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

export default function MemberProfileScreen() {
  const router = useRouter();
  const { role } = useLocalSearchParams<{ role?: string }>();
  if (role !== 'applicant' && role !== 'recruiter') return <Subscreen title="프로필"><AppText variant="section">프로필을 볼 수 없어요</AppText><AppText>현재 이 프로필에 접근할 수 없어요.</AppText><Button label="홈으로 이동" onPress={() => router.replace('/')}/></Subscreen>;
  const applicant = role === 'applicant';
  const name = applicant ? '신청자 B' : '모집자 A';
  return <Subscreen title="프로필">
    {applicant && <Badge label="승인 대기 · 작성자 확인" tone="accent"/>}
    <Avatar accessibilityLabel={`${name} 프로필`}/>
    <AppText variant="section">{name}</AppText>
    <Card><AppText>활동 지역 · 중구 · 예시</AppText><AppText>{applicant ? '가볍게 점심 먹고 싶어요.' : '편하게 함께 점심 먹어요.'}</AppText></Card>
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>활동 지역은 실제 만남 장소가 아닙니다. 가상 프로필이며 접근 자격은 실제 연결 후 확인해야 합니다.</AppText>
    <Button label="이용자 신고" variant="secondary" onPress={() => router.push({ pathname: '/report', params: { target: name } })}/>
  </Subscreen>;
}


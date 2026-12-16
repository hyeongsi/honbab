import { useRouter, type Href } from 'expo-router';
import { Platform, StyleSheet, View } from 'react-native';
import { AppText, Button } from '../../common/components';
import { Subscreen } from '../../common/components/Subscreen';
import { semantic } from '../../common/theme/tokens';

type Entry = { label: string; href: Href; description?: string; webOnly?: boolean };
type Section = { title: string; entries: Entry[] };
const sections: Section[] = [
  { title: '기본 화면', entries: [
    { label: '홈', href: '/' }, { label: '모집', href: '/recruitment' }, { label: '매칭', href: '/matching' }, { label: '채팅 목록', href: '/chat' }, { label: '마이', href: '/my' },
  ] },
  { title: '홈 · 모집 · 약속', entries: [
    { label: '탐색 동네', href: '/explore-region' },
    { label: '모집글 상세 · 참여 신청', href: { pathname: '/meal/[id]', params: { id: '1' } }, description: '상세 화면에서 참여 신청으로 이동' },
    { label: '모집글 작성', href: '/recruitment-write' }, { label: '모집 관리', href: '/recruitment-manage' },
    { label: '모집 조건 관리', href: '/recruitment-actions' }, { label: '참여 신청 상세', href: '/application-detail' },
    { label: '변경된 신청 조건', href: '/application-changes' }, { label: '확정 약속 상세', href: '/appointment-detail' },
    { label: '만남 장소 관리', href: '/meeting-place' }, { label: '식사 조건 변경', href: '/change-terms' }, { label: '변경 제안 응답', href: '/change-response' },
  ] },
  { title: '매칭 · 채팅', entries: [
    { label: '식사 제안 작성', href: '/proposal-write' }, { label: '받은 · 보낸 제안', href: '/offers' },
    { label: '약속 채팅', href: { pathname: '/conversation/[id]', params: { id: 'review' } } },
    ...(__DEV__ ? [{ label: '취소 후 채팅 · 가상 상태', href: { pathname: '/conversation/[id]' as const, params: { id: 'review', reviewState: 'cancelled-group' } } }] : []),
  ] },
  { title: '프로필 · 신고', entries: [
    { label: '프로필 수정', href: '/profile-edit' }, { label: '등록 동네 관리', href: '/region-management' },
    { label: '모집자 프로필', href: { pathname: '/member-profile', params: { role: 'recruiter' } } },
    { label: '신청자 프로필', href: { pathname: '/member-profile', params: { role: 'applicant' } } },
    { label: '신고 대상 선택', href: '/report-target' }, { label: '신고 작성 · 내용 확인', href: '/report' },
  ] },
  { title: '검수 도구', entries: [
    { label: '화면별 상태 검수', href: '/state-review', description: '모집·제안·위치·채팅의 가상 상태 확인' },
    { label: '공통 컴포넌트 검수', href: '/component-review' },
    { label: '디자인 시스템 쇼케이스', href: '/design-system', webOnly: true },
  ] },
];

export default function ScreenReviewIndex() {
  const router = useRouter();

  return <Subscreen title="화면 검수 목록">
    <AppText variant="section">구현된 화면 둘러보기</AppText>
    <AppText style={styles.muted}>검수용 목록입니다. 화면의 데이터는 예시이며 실제 저장·전송과 권한 검증은 연결되지 않았습니다.</AppText>
    <AppText variant="caption" style={styles.muted}>화면을 확인한 뒤 기기의 뒤로 가기 또는 화면 상단의 뒤로 가기를 이용해 목록으로 돌아오세요.</AppText>
    {sections.map((section) => <View key={section.title} style={styles.section}>
      <AppText variant="bodyStrong">{section.title}</AppText>
      {section.entries.filter((entry) => !entry.webOnly || Platform.OS === 'web').map((entry) => <View key={entry.label} style={styles.entry}>
        <Button label={entry.label} variant="secondary" onPress={() => router.push(entry.href)}/>
        {!!entry.description && <AppText variant="caption" style={styles.muted}>{entry.description}</AppText>}
      </View>)}
    </View>)}
  </Subscreen>;
}
const styles = StyleSheet.create({ section: { gap: semantic.space.item }, entry: { gap: semantic.space.inline }, muted: { color: semantic.color.textSecondary } });

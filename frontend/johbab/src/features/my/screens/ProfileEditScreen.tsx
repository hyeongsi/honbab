import { useState } from 'react';
import { useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText, Button, Input } from '../../../common/components';
import { component, semantic } from '../../../common/theme/tokens';

export default function ProfileEditScreen() {
  const router = useRouter();
  const [nickname, setNickname] = useState('지우님');
  const [introduction, setIntroduction] = useState('맛있는 식사와 좋은 대화를 함께하고 싶어요!');
  const [notice, setNotice] = useState('');
  const back = () => router.canGoBack() ? router.back() : router.replace('/my');
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={back} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong">프로필 수정</AppText></View>
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">
      <AppText variant="section">프로필 수정</AppText>
      <Input label="닉네임 · 필수" error={notice === '닉네임을 입력해 주세요.' ? notice : undefined} value={nickname} onChangeText={(value) => { setNickname(value); setNotice(''); }}/>
      <Input label="소개" value={introduction} onChangeText={(value) => { setIntroduction(value); setNotice(''); }} multiline/>
      <AppText variant="caption" style={styles.muted}>사진과 소개는 선택 항목입니다. 공개 항목과 입력 제한은 확정 후 적용됩니다.</AppText>
      {!!notice && <AppText accessibilityLiveRegion="polite" style={styles.muted}>{notice}</AppText>}
      <Button label="저장" onPress={() => setNotice(nickname.trim() ? '프로필 저장 기능이 아직 연결되지 않았습니다.' : '닉네임을 입력해 주세요.')}/>
      <AppText variant="caption" style={styles.muted}>검수용 예시이며 변경 사항은 저장되지 않습니다.</AppText>
    </ScrollView>
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background }, container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight }, back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' }, content: { padding: semantic.space.screen, gap: semantic.space.section }, muted: { color: semantic.color.textSecondary },
});


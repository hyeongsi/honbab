import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Bell, CircleHelp, Info, MapPin, Pencil, Settings, SlidersHorizontal, UserRound } from 'lucide-react-native';
import { Alert, Image, Platform, Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';

import { AppText, BottomNavigation, Button, ScreenHeader, type NavigationRoute } from '../../../common/components';
import { ExposureSetting, ProfileCard, SettingsRow } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';

// 원본 이미지에서 프로필 영역만 표시하는 개발 검수용 예시입니다.
const referenceImage = require('../../../../assets/my-reference.png');

export default function MyScreen() {
  const router = useRouter();
  const [visible, setVisible] = useState(false);
  const [message, setMessage] = useState('');
  const unavailable = () => {
    if (Platform.OS === 'web') setMessage('아직 연결되지 않은 기능입니다.');
    else Alert.alert('준비 중', '아직 연결되지 않은 기능입니다.');
  };
  const navigate = (route: NavigationRoute) => {
    if (route === 'home') router.replace('/');
    else if (route === 'matching') router.replace('/matching');
    else if (route === 'recruitment') router.replace('/recruitment');
    else if (route === 'chat') router.replace('/chat');
  };
  const settings = [
    { label: '알림 설정', Icon: Bell },
    { label: '앱 설정', Icon: SlidersHorizontal },
    { label: '이용 안내', Icon: Info },
    { label: '도움말', Icon: CircleHelp },
  ];

  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
    <View style={styles.container}>
      <ScreenHeader title="마이" action={<Pressable accessibilityRole="button" accessibilityLabel="설정" onPress={unavailable} style={styles.iconButton}><Settings size={component.icon.large} color={semantic.color.text}/></Pressable>}/>
      <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
        <ProfileCard variant="my" name="지우님" description={'맛있는 식사와 좋은 대화를\n함께하고 싶어요!'} imageContent={<Image source={referenceImage} accessible={false} style={styles.referenceImage}/>} action={<Button label="프로필 수정" variant="secondary" leadingIcon={<Pencil size={component.icon.medium} color={semantic.color.text}/>} onPress={unavailable} style={styles.editButton}/>}/>
        <View style={styles.mainSettings}>
          <ExposureSetting label="사람 찾기 노출" description="매칭에서 내 프로필을 다른 이웃에게 보여줘요." icon={<UserRound size={component.icon.large} color={semantic.color.textLink}/>} value={visible} onValueChange={(value) => { setVisible(value); setMessage('검수용 상태이며 실제 설정은 저장되지 않습니다.'); }}/>
          <SettingsRow label="등록한 동네" description="한솔동, 새빛동" icon={<MapPin size={component.icon.large} color={semantic.color.textLink}/>} outlined onPress={unavailable}/>
        </View>
        <View>{settings.map(({label, Icon}) => <SettingsRow key={label} label={label} icon={<Icon size={component.icon.large} color={semantic.color.text}/>} onPress={unavailable}/>)}</View>
        <AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 프로필과 설정입니다.</AppText>
        {!!message && <AppText accessibilityLiveRegion="polite" variant="caption" style={styles.note}>{message}</AppText>}
      </ScrollView>
      <BottomNavigation activeRoute="my" onNavigate={navigate}/>
    </View>
  </SafeAreaView>;
}

const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center', backgroundColor: semantic.color.background },
  iconButton: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x4, paddingTop: primitive.space.x4, paddingBottom: primitive.space.x6, gap: primitive.space.x6 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -15, top: -108 },
  editButton: { alignSelf: 'flex-start', minHeight: semantic.layout.touchTargetMin },
  mainSettings: { gap: primitive.space.x3 },
  note: { color: semantic.color.textSecondary },
});

import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Bell, CircleHelp, Info, MapPin, Pencil, Settings, SlidersHorizontal, UserRound } from 'lucide-react-native';
import { Image, Pressable, ScrollView, StyleSheet, View } from 'react-native';

import { AppText, Button, ScreenHeader } from '../../../common/components';
import { ExposureSetting, ProfileCard, SettingsRow } from '../../../common/components/patterns';
import { component, primitive, semantic } from '../../../common/theme/tokens';
import { AppScreen } from '../../../common/components/AppScreen';
import { usePreviewNotice } from '../../../common/components/usePreviewNotice';

// 원본 이미지에서 프로필 영역만 표시하는 개발 검수용 예시입니다.
const referenceImage = require('../../../../assets/my-reference.png');

export default function MyScreen() {
  const router = useRouter();
  const [visible, setVisible] = useState(false);
  const { message, setMessage, unavailable } = usePreviewNotice();
  const settings = [
    { label: '알림 설정', Icon: Bell },
    { label: '앱 설정', Icon: SlidersHorizontal },
    { label: '이용 안내', Icon: Info },
    { label: '도움말', Icon: CircleHelp },
  ];

  return <AppScreen activeRoute="my" notice={message} onDismissNotice={() => setMessage('')}>
      <ScreenHeader title="마이" action={<Pressable accessibilityRole="button" accessibilityLabel="설정" onPress={unavailable} style={styles.iconButton}><Settings size={component.icon.large} color={semantic.color.text}/></Pressable>}/>
      <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
        <ProfileCard variant="my" name="지우님" description={'맛있는 식사와 좋은 대화를\n함께하고 싶어요!'} imageContent={<Image source={referenceImage} accessible={false} style={styles.referenceImage}/>} action={<Button label="프로필 수정" variant="secondary" leadingIcon={<Pencil size={component.icon.medium} color={semantic.color.text}/>} onPress={() => router.push('/profile-edit')} style={styles.editButton}/>}/>
        <View style={styles.mainSettings}>
          <ExposureSetting label="사람 찾기 노출" description="매칭에서 내 프로필을 다른 이웃에게 보여줘요." icon={<UserRound size={component.icon.large} color={semantic.color.textLink}/>} value={visible} onValueChange={(value) => { setVisible(value); setMessage('검수용 상태이며 실제 설정은 저장되지 않습니다.'); }}/>
          <SettingsRow label="등록한 동네" description="한솔동, 새빛동" icon={<MapPin size={component.icon.large} color={semantic.color.textLink}/>} outlined onPress={() => router.push('/region-management')}/>
        </View>
        <View>{settings.map(({label, Icon}) => <SettingsRow key={label} label={label} icon={<Icon size={component.icon.large} color={semantic.color.text}/>} onPress={unavailable}/>)}</View>
        <AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 프로필과 설정입니다.</AppText>
        
      </ScrollView></AppScreen>;
}

const styles = StyleSheet.create({

  iconButton: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x4, paddingTop: primitive.space.x4, paddingBottom: primitive.space.x6, gap: primitive.space.x6 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -15, top: -108 },
  editButton: { alignSelf: 'flex-start', minHeight: semantic.layout.touchTargetMin },
  mainSettings: { gap: primitive.space.x3 },
  note: { color: semantic.color.textSecondary },
});

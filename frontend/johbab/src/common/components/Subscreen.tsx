import type { ReactNode } from 'react';
import { useRouter } from 'expo-router';
import { ArrowLeft } from 'lucide-react-native';
import { Pressable, ScrollView, StyleSheet, View } from 'react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText } from './index';
import { component, semantic } from '../theme/tokens';

export function Subscreen({ title, children, onBack, footer }: { title: string; children: ReactNode; onBack?: () => void; footer?: ReactNode }) {
  const router = useRouter();
  const back = onBack ?? (() => { if (router.canGoBack()) router.back(); else router.replace('/'); });
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}><View style={styles.container}>
    <View style={styles.header}><Pressable accessibilityRole="button" accessibilityLabel="뒤로 가기" onPress={back} style={styles.back}><ArrowLeft size={component.icon.large} color={semantic.color.text}/></Pressable><AppText variant="bodyStrong" numberOfLines={1} style={styles.title}>{title}</AppText></View>
    <ScrollView contentContainerStyle={styles.content} keyboardShouldPersistTaps="handled">{children}</ScrollView>
    {footer}
  </View></SafeAreaView>;
}
const styles = StyleSheet.create({
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center' },
  header: { flexDirection: 'row', alignItems: 'center', paddingHorizontal: semantic.space.screen, minHeight: semantic.layout.headerMinHeight },
  back: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, justifyContent: 'center' },
  title: { flex: 1, minWidth: 0 },
  content: { padding: semantic.space.screen, gap: semantic.space.section },
});

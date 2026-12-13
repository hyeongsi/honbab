import type { ReactNode } from 'react';
import { useRouter } from 'expo-router';
import { Pressable, StyleSheet, View } from 'react-native';
import { X } from 'lucide-react-native';
import { SafeAreaView } from 'react-native-safe-area-context';
import { AppText, BottomNavigation, type NavigationRoute } from './index';
import { component, primitive, semantic } from '../theme/tokens';

const routes = { home: '/', matching: '/matching', recruitment: '/recruitment', chat: '/chat', my: '/my' } as const;

export function AppScreen({ activeRoute, children, notice, onDismissNotice }: { activeRoute: NavigationRoute; children: ReactNode; notice?: string; onDismissNotice?: () => void }) {
  const router = useRouter();
  return <SafeAreaView style={styles.safe} edges={['top', 'bottom']}>
    <View style={styles.container}>
      {children}
      {!!notice && <View style={styles.notice} accessibilityLiveRegion="polite"><AppText variant="caption" style={styles.noticeText}>{notice}</AppText><Pressable accessibilityRole="button" accessibilityLabel="안내 닫기" onPress={onDismissNotice} style={styles.dismiss}><X size={component.icon.medium} color={semantic.color.text}/></Pressable></View>}
      <BottomNavigation activeRoute={activeRoute} onNavigate={(route) => { if (route !== activeRoute) router.replace(routes[route]); }}/>
    </View>
  </SafeAreaView>;
}

const styles = StyleSheet.create({
  noticeText: { flex: 1 },
  dismiss: { width: semantic.layout.touchTargetMin, height: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center' },
  notice: { flexDirection: 'row', alignItems: 'center', position: 'absolute', zIndex: 1, bottom: semantic.layout.bottomNavHeight + primitive.space.x2, left: semantic.space.screen, right: semantic.space.screen, padding: primitive.space.x3, borderRadius: primitive.radius.md, backgroundColor: semantic.color.surfaceWarm, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.borderDecorative },
  safe: { flex: 1, backgroundColor: semantic.color.background },
  container: { flex: 1, width: '100%', maxWidth: semantic.layout.contentMaxWidth, alignSelf: 'center', backgroundColor: semantic.color.background },
});



import type { ReactNode } from 'react';
import { Modal, StyleSheet, View } from 'react-native';
import { AppText, Button, Card } from './index';
import { primitive, semantic } from '../theme/tokens';

export function ConfirmDialog({ visible, title, children, confirmLabel, onConfirm, onCancel }: { visible: boolean; title: string; children: ReactNode; confirmLabel: string; onConfirm: () => void; onCancel: () => void }) {
  return <Modal visible={visible} transparent animationType="fade" onRequestClose={onCancel}>
    <View style={styles.overlay} role="dialog" aria-modal accessibilityViewIsModal accessibilityLabel={title}><Card style={styles.dialog}><View style={styles.content}>
      <AppText variant="section" accessibilityRole="header">{title}</AppText><AppText>{children}</AppText>
      <Button label={confirmLabel} onPress={onConfirm}/><Button label="돌아가기" variant="secondary" onPress={onCancel}/>
    </View></Card></View>
  </Modal>;
}
const styles = StyleSheet.create({
  overlay: { flex: 1, backgroundColor: 'rgba(0,0,0,0.45)', alignItems: 'center', justifyContent: 'center', padding: semantic.space.screen },
  dialog: { width: '100%', maxWidth: semantic.layout.contentMaxWidth }, content: { gap: primitive.space.x4 },
});


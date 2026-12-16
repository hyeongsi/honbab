import { ActivityIndicator, StyleSheet, View } from 'react-native';
import { AppText, Button } from './index';
import { semantic } from '../theme/tokens';

type DataStateProps =
  | { state: 'loading'; title: string }
  | { state: 'empty' | 'error'; title: string; description?: string; actionLabel?: string; onAction?: () => void };

export function DataState(props: DataStateProps) {
  return <View style={styles.container} accessibilityLiveRegion="polite">
    {props.state === 'loading' && <ActivityIndicator color={semantic.color.primary}/>}
    <AppText variant="bodyStrong" accessibilityRole="header">{props.title}</AppText>
    {props.state !== 'loading' && !!props.description && <AppText style={styles.description}>{props.description}</AppText>}
    {props.state !== 'loading' && props.actionLabel && props.onAction && <Button label={props.actionLabel} onPress={props.onAction}/>}
  </View>;
}
const styles = StyleSheet.create({ container: { paddingVertical: semantic.space.section, gap: semantic.space.item, alignItems: 'stretch' }, description: { color: semantic.color.textSecondary } });

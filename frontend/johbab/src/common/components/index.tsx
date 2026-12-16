import { useState, type ReactNode } from 'react';
import { ClipboardList, House, MessageCircle, UserRound, Users } from 'lucide-react-native';
import {
  ActivityIndicator, Image, Pressable, StyleSheet, Text, TextInput, View,
  type ImageSourcePropType, type PressableProps, type StyleProp, type TextInputProps,
  type TextProps, type TextStyle, type ViewStyle,
} from 'react-native';

import { component, primitive, semantic } from '../theme/tokens';

type TextVariant = keyof typeof semantic.typography;

export function AppText({ variant = 'body', style, ...props }: TextProps & { variant?: TextVariant }) {
  return <Text {...props} style={[semantic.typography[variant], styles.text, style]} />;
}

type ButtonProps = Omit<PressableProps, 'children' | 'style'> & {
  label: string;
  variant?: 'primary' | 'secondary';
  loading?: boolean;
  leadingIcon?: ReactNode;
  labelStyle?: StyleProp<TextStyle>;
  style?: StyleProp<ViewStyle>;
};

export function Button({ label, variant = 'primary', loading = false, leadingIcon, labelStyle, disabled = false, style, accessibilityState, ...props }: ButtonProps) {
  const [focused, setFocused] = useState(false);
  const [hovered, setHovered] = useState(false);
  const blocked = disabled || loading;
  const displayLabel = loading ? '처리 중' : label;
  return (
    <Pressable
      {...props}
      accessibilityRole="button"
      accessibilityLabel={props.accessibilityLabel ?? label}
      accessibilityState={{ ...accessibilityState, disabled: blocked, busy: loading }}
      disabled={blocked}
      onFocus={(event) => { setFocused(true); props.onFocus?.(event); }}
      onBlur={(event) => { setFocused(false); props.onBlur?.(event); }}
      onHoverIn={(event) => { setHovered(true); props.onHoverIn?.(event); }}
      onHoverOut={(event) => { setHovered(false); props.onHoverOut?.(event); }}
      style={({ pressed }) => [styles.button, variant === 'primary' ? styles.buttonPrimary : styles.buttonSecondary,
        (pressed || hovered) && !blocked && (variant === 'primary' ? styles.buttonPressed : styles.secondaryPressed),
        focused && !blocked && styles.focused, disabled && styles.disabled, style]}
    >
      {!loading && leadingIcon}
      {loading && <ActivityIndicator color={variant === 'primary' ? component.button.foreground : semantic.color.text} />}
      <Text style={[styles.buttonLabel, variant === 'primary' ? styles.primaryLabel : styles.secondaryLabel, labelStyle]}>{displayLabel}</Text>
    </Pressable>
  );
}

type CardProps = { children: ReactNode; surface?: 'warm' | 'default'; style?: StyleProp<ViewStyle> };
export function Card({ children, surface = 'default', style }: CardProps) {
  return <View style={[styles.card, surface === 'warm' && styles.cardWarm, style]}>{children}</View>;
}

type ChoiceProps = Omit<PressableProps, 'children' | 'style'> & { label: string; selected?: boolean };
export function Chip({ label, variant = 'pill', selected = false, disabled = false, accessibilityState, ...props }: ChoiceProps & { variant?: 'pill' | 'filter' }) {
  const [focused, setFocused] = useState(false);
  const [hovered, setHovered] = useState(false);
  return (
    <Pressable {...props} accessibilityRole="button" accessibilityLabel={props.accessibilityLabel ?? label}
      aria-pressed={selected} accessibilityState={{ ...accessibilityState, selected, disabled }} disabled={disabled}
      onFocus={(event) => { setFocused(true); props.onFocus?.(event); }}
      onBlur={(event) => { setFocused(false); props.onBlur?.(event); }}
      onHoverIn={(event) => { setHovered(true); props.onHoverIn?.(event); }}
      onHoverOut={(event) => { setHovered(false); props.onHoverOut?.(event); }}
      style={({ pressed }) => [styles.choiceHit, focused && !disabled && styles.focused, disabled && styles.disabled, (pressed || hovered) && !disabled && styles.choicePressed]}>
      <View style={[styles.chip, variant === 'filter' && styles.filterChip, selected && styles.chipSelected]}>
        <Text style={[styles.choiceText, selected && styles.chipSelectedText]}>{label}</Text>
      </View>
    </Pressable>
  );
}

export function Tab({ label, badge, selected = false, disabled = false, accessibilityState, ...props }: ChoiceProps & { badge?: string }) {
  const [focused, setFocused] = useState(false);
  const [hovered, setHovered] = useState(false);
  return (
    <Pressable {...props} accessibilityRole="tab" accessibilityLabel={props.accessibilityLabel ?? label}
      aria-selected={selected} accessibilityState={{ ...accessibilityState, selected, disabled }} disabled={disabled}
      onFocus={(event) => { setFocused(true); props.onFocus?.(event); }}
      onBlur={(event) => { setFocused(false); props.onBlur?.(event); }}
      onHoverIn={(event) => { setHovered(true); props.onHoverIn?.(event); }}
      onHoverOut={(event) => { setHovered(false); props.onHoverOut?.(event); }}
      style={({ pressed }) => [styles.tab, selected && styles.tabSelected, focused && !disabled && styles.focused, disabled && styles.disabled, (pressed || hovered) && !disabled && styles.choicePressed]}>
      <View style={styles.tabContent}><Text style={[styles.choiceText, selected && styles.tabSelectedText]}>{label}</Text>{badge && <View style={styles.tabBadge}><Text style={styles.tabBadgeText}>{badge}</Text></View>}</View>
    </Pressable>
  );
}

export function Tabs({ children }: { children: ReactNode }) {
  return <View accessibilityRole="tablist" style={styles.tabs}>{children}</View>;
}

type BadgeTone = 'success' | 'warning' | 'error' | 'neutral' | 'accent';
const badgeColors: Record<BadgeTone, { backgroundColor: string; color: string }> = {
  success: { backgroundColor: semantic.color.successSurface, color: semantic.color.success },
  warning: { backgroundColor: semantic.color.warningSurface, color: semantic.color.warning },
  error: { backgroundColor: semantic.color.errorSurface, color: semantic.color.error },
  neutral: { backgroundColor: semantic.color.surfaceMuted, color: semantic.color.text },
  accent: { backgroundColor: semantic.color.surfaceWarm, color: semantic.color.textLink },
};
export function Badge({ label, tone = 'neutral' }: { label: string; tone?: BadgeTone }) {
  return <View style={[styles.badge, { backgroundColor: badgeColors[tone].backgroundColor }]}><Text style={[styles.badgeText, { color: badgeColors[tone].color }]}>{label}</Text></View>;
}

type AvatarProps = { source?: ImageSourcePropType | null; size?: 'small' | 'medium' | 'large'; accessibilityLabel?: string };
export function Avatar({ source, size = 'large', accessibilityLabel }: AvatarProps) {
  const [failedSource, setFailedSource] = useState<ImageSourcePropType | null>(null);
  const dimension = component.avatar[size];
  const frame = { width: dimension, height: dimension, borderRadius: dimension / 2 };
  return (
    <View accessible={!!accessibilityLabel} accessibilityLabel={accessibilityLabel} style={[styles.avatar, frame]}>
      {source && failedSource !== source ? <Image source={source} style={frame} resizeMode="cover" onError={() => setFailedSource(source)} /> :
        <Text accessible={false} style={styles.avatarFallback}>●</Text>}
    </View>
  );
}

type InputProps = TextInputProps & { label: string; error?: string };
export function Input({ label, error, editable = true, style, ...props }: InputProps) {
  const [focused, setFocused] = useState(false);
  return (
    <View style={styles.inputGroup}>
      <AppText variant="label">{label}</AppText>
      <TextInput {...props} accessibilityLabel={props.accessibilityLabel ?? label} editable={editable}
        onFocus={(event) => { setFocused(true); props.onFocus?.(event); }}
        onBlur={(event) => { setFocused(false); props.onBlur?.(event); }}
        accessibilityHint={error ?? props.accessibilityHint}
        style={[styles.input, focused && styles.inputFocused, !!error && styles.inputError, !editable && styles.disabled, style]} />
      {!!error && <Text accessibilityLiveRegion="polite" style={styles.errorText}>{error}</Text>}
    </View>
  );
}

export function Toggle({ label, value, onValueChange, disabled = false }: { label: string; value: boolean; onValueChange: (value: boolean) => void; disabled?: boolean }) {
  const [focused, setFocused] = useState(false);
  return <Pressable onFocus={() => setFocused(true)} onBlur={() => setFocused(false)} accessibilityRole="switch" aria-checked={value} accessibilityLabel={label} accessibilityState={{ checked: value, disabled }}
    disabled={disabled} onPress={() => onValueChange(!value)} style={[styles.toggleHit, focused && !disabled && styles.focused, disabled && styles.disabled]}>
    <View style={[styles.toggleTrack, value && styles.toggleTrackOn]}>
      <View style={styles.toggleThumb} />
    </View>
  </Pressable>;
}

export function ScreenHeader({ title, subtitle, action }: { title: string; subtitle?: string; action?: ReactNode }) {
  return <View style={styles.header}><View style={styles.headerText}><AppText variant="title" accessibilityRole="header">{title}</AppText>{subtitle && <AppText style={styles.subtitle}>{subtitle}</AppText>}</View>{action}</View>;
}

export type NavigationRoute = 'matching' | 'recruitment' | 'home' | 'chat' | 'my';
const navigationItems: { route: NavigationRoute; label: string }[] = [
  { route: 'matching', label: '매칭' }, { route: 'recruitment', label: '모집' },
  { route: 'home', label: '홈' }, { route: 'chat', label: '채팅' }, { route: 'my', label: '마이' },
];
const navigationIcons = { matching: Users, recruitment: ClipboardList, home: House, chat: MessageCircle, my: UserRound } as const;
export function BottomNavigation({ activeRoute, onNavigate, renderIcon }: {
  activeRoute: NavigationRoute;
  onNavigate: (route: NavigationRoute) => void;
  renderIcon?: (route: NavigationRoute, color: string, size: number) => ReactNode;
}) {
  return <View accessibilityRole="tablist" style={styles.navigation}>{navigationItems.map(({ route, label }) => {
    const selected = route === activeRoute;
    const color = selected ? semantic.color.textLink : semantic.color.text;
    const Icon = navigationIcons[route];
    return <Pressable key={route} accessibilityRole="tab" accessibilityLabel={label} aria-selected={selected} accessibilityState={{ selected }}
      onPress={() => onNavigate(route)} style={styles.navigationItem}>
      <View aria-hidden>{renderIcon ? renderIcon(route, color, component.bottomNavigation.iconSize) : <Icon color={color} size={component.bottomNavigation.iconSize} strokeWidth={2} />}</View>
      <Text style={[styles.navigationLabel, { color }]}>{label}</Text>
    </Pressable>;
  })}</View>;
}

const styles = StyleSheet.create({
  text: { color: semantic.color.text },
  button: { minHeight: component.button.minHeight, paddingHorizontal: component.button.paddingHorizontal, paddingVertical: primitive.space.x2, gap: component.button.gap, borderRadius: component.button.radius, alignItems: 'center', justifyContent: 'center', flexDirection: 'row' },
  buttonPrimary: { backgroundColor: component.button.background },
  buttonSecondary: { backgroundColor: semantic.color.surface, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.borderControl },
  buttonPressed: { backgroundColor: semantic.color.primaryPressed },
  secondaryPressed: { backgroundColor: semantic.color.surfaceMuted },
  focused: { outlineColor: semantic.color.focus, outlineStyle: 'solid', outlineWidth: primitive.borderWidth.focus },
  buttonLabel: { textAlign: 'center', flexShrink: 1 },
  primaryLabel: { color: component.button.foreground, fontSize: component.button.fontSize, lineHeight: component.button.lineHeight, fontWeight: component.button.fontWeight },
  secondaryLabel: { ...semantic.typography.label, color: semantic.color.text },
  disabled: { opacity: primitive.opacity.disabled },
  card: { padding: component.card.padding, borderRadius: component.card.radius, borderWidth: component.card.borderWidth, borderColor: component.card.borderColor, backgroundColor: semantic.color.surface },
  cardWarm: { backgroundColor: semantic.color.surfaceWarm },
  choiceHit: { minWidth: component.chip.touchTargetMin, minHeight: component.chip.touchTargetMin, justifyContent: 'center', alignSelf: 'flex-start' },
  choicePressed: { opacity: 0.8 },
  chip: { minHeight: component.chip.minHeight, paddingHorizontal: component.chip.paddingHorizontal, borderRadius: component.chip.radius, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.borderControl, justifyContent: 'center' },
  filterChip: { borderRadius: primitive.radius.lg, minHeight: primitive.size.x10, paddingHorizontal: primitive.space.x4 },
  chipSelected: { backgroundColor: semantic.color.textLink, borderColor: semantic.color.textLink },
  choiceText: { ...semantic.typography.caption, color: semantic.color.text, fontWeight: primitive.fontWeight.semibold, textAlign: 'center' },
  chipSelectedText: { color: primitive.color.white },
  tab: { minWidth: semantic.layout.touchTargetMin, minHeight: semantic.layout.touchTargetMin, paddingHorizontal: primitive.space.x3, paddingVertical: primitive.space.x2, justifyContent: 'center', borderBottomWidth: primitive.borderWidth.focus, borderBottomColor: 'transparent' },
  tabContent: { flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: primitive.space.x1 },
  tabBadge: { minWidth: primitive.size.x5, height: primitive.size.x5, borderRadius: primitive.radius.pill, backgroundColor: semantic.color.primary, alignItems: 'center', justifyContent: 'center' },
  tabBadgeText: { color: primitive.color.white, fontSize: primitive.fontSize.xs, fontWeight: primitive.fontWeight.bold },
  tabSelected: { borderBottomColor: semantic.color.textLink },
  tabSelectedText: { color: semantic.color.textLink },
  tabs: { flexDirection: 'row' },
  badge: { alignSelf: 'flex-start', minHeight: component.badge.minHeight, paddingHorizontal: component.badge.paddingHorizontal, borderRadius: component.badge.radius, justifyContent: 'center' },
  badgeText: { ...semantic.typography.caption, fontWeight: primitive.fontWeight.semibold },
  avatar: { backgroundColor: semantic.color.surfaceMuted, alignItems: 'center', justifyContent: 'center', overflow: 'hidden' },
  avatarFallback: { color: semantic.color.textSecondary },
  inputGroup: { gap: primitive.space.x2 },
  input: { ...semantic.typography.body, color: semantic.color.text, minHeight: component.input.minHeight, paddingHorizontal: component.input.paddingHorizontal, borderWidth: component.input.borderWidth, borderColor: component.input.borderColor, borderRadius: component.input.radius, backgroundColor: semantic.color.surface },
  inputFocused: { borderWidth: primitive.borderWidth.focus, borderColor: semantic.color.focus },
  inputError: { borderWidth: primitive.borderWidth.focus, borderColor: semantic.color.error },
  errorText: { ...semantic.typography.caption, color: semantic.color.error },
  toggleHit: { minWidth: component.toggle.touchTargetMin, minHeight: component.toggle.touchTargetMin, justifyContent: 'center', alignItems: 'center' },
  toggleTrack: { width: component.toggle.width, height: component.toggle.height, borderRadius: component.toggle.height / 2, backgroundColor: semantic.color.borderControl, justifyContent: 'center', paddingHorizontal: primitive.space.x1 },
  toggleTrackOn: { backgroundColor: semantic.color.primary, alignItems: 'flex-end' },
  toggleThumb: { width: component.toggle.thumb, height: component.toggle.thumb, borderRadius: component.toggle.thumb / 2, backgroundColor: primitive.color.white },
  header: { minHeight: component.header.minHeight, paddingHorizontal: component.header.paddingHorizontal, flexDirection: 'row', alignItems: 'center', gap: primitive.space.x2 },
  headerText: { flex: 1, paddingVertical: primitive.space.x2 },
  subtitle: { color: semantic.color.textSecondary },
  navigation: { minHeight: component.bottomNavigation.height, flexDirection: 'row', backgroundColor: semantic.color.surface, borderTopWidth: primitive.borderWidth.thin, borderTopColor: semantic.color.borderDecorative },
  navigationItem: { flex: 1, minHeight: semantic.layout.touchTargetMin, alignItems: 'center', justifyContent: 'center', gap: primitive.space.x1 },
  navigationLabel: { fontSize: primitive.fontSize.xs, lineHeight: primitive.lineHeight.xs },
});

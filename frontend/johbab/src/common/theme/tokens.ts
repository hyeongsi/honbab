/** UX-DS-001 v0.5.0: Draft design-token source. Values are proposals unless noted. */
export const primitive = {
  color: {
    white: '#FFFFFF', ink: '#1A1A1A', gray700: '#595959', gray500: '#767676',
    gray200: '#E1E1E1', gray100: '#F4F4F4', orange700: '#A92E0A',
    orange500: '#EB6638', orange550: '#DB592D', orange600: '#C83D12', orange100: '#FFF3ED', green700: '#1D704B',
    green100: '#E6F5ED', amber700: '#805600', amber100: '#FFF4D6',
    red700: '#B3261E', red100: '#FCEBE9',
  },
  space: { zero: 0, x1: 4, x2: 8, x3: 12, x4: 16, x5: 20, x6: 24, x8: 32, x10: 40 },
  size: { x4: 16, x5: 20, x6: 24, x8: 32, x10: 40, x11: 44, x12: 48, x14: 56, x16: 64, x20: 80, x24: 96 },
  radius: { none: 0, sm: 8, md: 12, lg: 16, xl: 20, pill: 999 },
  borderWidth: { none: 0, thin: 1, focus: 2 },
  fontSize: { xs: 12, sm: 14, md: 16, lg: 18, xl: 20, xxl: 24, display: 28 },
  lineHeight: { xs: 18, sm: 20, md: 24, lg: 26, xl: 28, xxl: 32, display: 36 },
  fontWeight: { regular: '400', medium: '500', semibold: '600', bold: '700' },
  letterSpacing: { normal: 0 },
  durationMs: { none: 0, fast: 120, normal: 180, slow: 240 },
  opacity: { disabled: 0.45 },
  breakpoint: { compact: 0, medium: 600, expanded: 840 },
} as const;

export const semantic = {
  color: {
    primary: primitive.color.orange500, primaryHover: primitive.color.orange550,
    primaryPressed: primitive.color.orange550, onPrimary: primitive.color.ink,
    background: primitive.color.white, surface: primitive.color.white,
    surfaceWarm: primitive.color.orange100, surfaceMuted: primitive.color.gray100,
    text: primitive.color.ink, textSecondary: primitive.color.gray700,
    textOnPrimary: primitive.color.ink, textLink: primitive.color.orange600,
    borderDecorative: primitive.color.gray200, borderControl: primitive.color.gray500,
    focus: primitive.color.orange700,
    success: primitive.color.green700, successSurface: primitive.color.green100,
    warning: primitive.color.amber700, warningSurface: primitive.color.amber100,
    error: primitive.color.red700, errorSurface: primitive.color.red100,
  },
  space: { screen: primitive.space.x4, section: primitive.space.x6, card: primitive.space.x4, item: primitive.space.x3, inline: primitive.space.x2 },
  layout: { contentMaxWidth: 600, screenPaddingCompact: primitive.space.x4, screenPaddingWide: primitive.space.x6, headerMinHeight: primitive.size.x14, bottomNavHeight: primitive.size.x16, touchTargetMin: primitive.size.x11 },
  typography: {
    // fontFamily is intentionally absent: use the platform system font.
    display: { fontSize: primitive.fontSize.display, lineHeight: primitive.lineHeight.display, fontWeight: primitive.fontWeight.bold, letterSpacing: primitive.letterSpacing.normal },
    title: { fontSize: primitive.fontSize.display, lineHeight: primitive.lineHeight.display, fontWeight: primitive.fontWeight.bold, letterSpacing: primitive.letterSpacing.normal },
    section: { fontSize: primitive.fontSize.xxl, lineHeight: primitive.lineHeight.xxl, fontWeight: primitive.fontWeight.bold, letterSpacing: primitive.letterSpacing.normal },
    body: { fontSize: primitive.fontSize.md, lineHeight: primitive.lineHeight.md, fontWeight: primitive.fontWeight.regular, letterSpacing: primitive.letterSpacing.normal },
    bodyStrong: { fontSize: primitive.fontSize.lg, lineHeight: primitive.lineHeight.lg, fontWeight: primitive.fontWeight.semibold, letterSpacing: primitive.letterSpacing.normal },
    label: { fontSize: primitive.fontSize.md, lineHeight: primitive.lineHeight.md, fontWeight: primitive.fontWeight.semibold, letterSpacing: primitive.letterSpacing.normal },
    caption: { fontSize: primitive.fontSize.sm, lineHeight: primitive.lineHeight.sm, fontWeight: primitive.fontWeight.regular, letterSpacing: primitive.letterSpacing.normal },
  },
  shadow: { card: { color: primitive.color.ink, opacity: 0.08, offsetX: 0, offsetY: 2, blur: 8, elevation: 2 } },
  motion: { durationFast: primitive.durationMs.fast, durationNormal: primitive.durationMs.normal, durationSlow: primitive.durationMs.slow, easing: 'ease-out' },
} as const;

export const component = {
  button: { minHeight: primitive.size.x12, paddingHorizontal: primitive.space.x4, gap: primitive.space.x2, radius: primitive.radius.md, background: semantic.color.primary, foreground: primitive.color.white, fontSize: primitive.fontSize.xl, lineHeight: primitive.lineHeight.xl, fontWeight: primitive.fontWeight.bold },
  input: { minHeight: primitive.size.x12, paddingHorizontal: primitive.space.x4, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.borderControl, radius: primitive.radius.md },
  icon: { small: primitive.size.x4, medium: primitive.size.x5, large: primitive.size.x6, touchTargetMin: semantic.layout.touchTargetMin },
  avatar: { small: primitive.size.x8, medium: primitive.size.x12, large: primitive.size.x20, radius: primitive.radius.pill },
  thumbnail: { small: primitive.size.x16, medium: primitive.size.x20, large: primitive.size.x24, radius: primitive.radius.md },
  card: { padding: primitive.space.x4, radius: primitive.radius.lg, background: semantic.color.surfaceWarm, borderWidth: primitive.borderWidth.thin, borderColor: semantic.color.borderDecorative },
  mealCard: { homeBackground: semantic.color.surfaceWarm, managementBackground: semantic.color.surface },
  chip: { minHeight: primitive.size.x8, paddingHorizontal: primitive.space.x3, radius: primitive.radius.pill, touchTargetMin: semantic.layout.touchTargetMin },
  badge: { minHeight: primitive.size.x6, paddingHorizontal: primitive.space.x2, radius: primitive.radius.pill },
  listRow: { minHeight: primitive.size.x14, paddingVertical: primitive.space.x3, gap: primitive.space.x3 },
  toggle: { width: 48, height: 28, thumb: 20, touchTargetMin: semantic.layout.touchTargetMin },
  header: { minHeight: semantic.layout.headerMinHeight, paddingHorizontal: semantic.layout.screenPaddingCompact },
  bottomNavigation: { height: semantic.layout.bottomNavHeight, iconSize: primitive.size.x6 },
} as const;

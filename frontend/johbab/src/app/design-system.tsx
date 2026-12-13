import Showcase from '../features/design-system/Showcase';

export default function DesignSystemRoute() {
  if (!__DEV__) return null;
  return <Showcase />;
}

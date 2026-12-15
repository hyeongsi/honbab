import { createContext, useContext, useState, type ReactNode } from 'react';

type PreviewRegion = '한솔동' | '새빛동';
type RegionContextValue = { region: PreviewRegion; selectRegion: (region: PreviewRegion) => void };
const RegionContext = createContext<RegionContextValue | null>(null);

/** Temporary in-memory selection for the current preview session. */
export function PreviewRegionProvider({ children }: { children: ReactNode }) {
  const [region, selectRegion] = useState<PreviewRegion>('한솔동');
  return <RegionContext.Provider value={{ region, selectRegion }}>{children}</RegionContext.Provider>;
}
export function usePreviewRegion() {
  const value = useContext(RegionContext);
  if (!value) throw new Error('PreviewRegionProvider is missing');
  return value;
}

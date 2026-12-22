import { createContext, useContext, useEffect, useRef, type ReactNode } from 'react';
import { chatSendStore } from './chatSendRegistry';
import { offerChangeStore } from '../../appointment/api/offerChangeActions';

/** Supplied by the future authenticated session, never by route params or public environment variables. */
export type ChatSession = { accountId: string; apiBaseUrl: string; getAccessToken(): Promise<string | null> };
const Context = createContext<ChatSession | null>(null);
export function ChatSessionProvider({ value, children }: { value: ChatSession | null; children: ReactNode }) {
  const accountId = value?.accountId;
  const generation = useRef(0);
  const previous = useRef<{ accountId?: string; baseUrl?: string }>({});
  const baseUrl = value?.apiBaseUrl;
  useEffect(() => {
    if (previous.current.accountId && (previous.current.accountId !== accountId || previous.current.baseUrl !== baseUrl)) { chatSendStore.clearAccount(previous.current.accountId); offerChangeStore.clearAccount(previous.current.accountId); }
    previous.current = { accountId, baseUrl };
    const tracker = generation;
    const current = ++tracker.current;
    return () => { queueMicrotask(() => { if (tracker.current === current && accountId) { chatSendStore.clearAccount(accountId); offerChangeStore.clearAccount(accountId); } }); };
  }, [accountId, baseUrl]);
  return <Context.Provider value={value}>{children}</Context.Provider>;
}
export function useChatSession(): ChatSession | null { return useContext(Context); }

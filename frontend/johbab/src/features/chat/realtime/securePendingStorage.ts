import { Platform } from 'react-native';
import * as Crypto from 'expo-crypto';
import * as SecureStore from 'expo-secure-store';
import { ChunkedPendingStorage, type PendingStorage } from './pendingStorage';
const options: SecureStore.SecureStoreOptions = { keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY };
const nativeStorage = new ChunkedPendingStorage({
  get: (key) => SecureStore.getItemAsync(key, options),
  set: (key, value) => SecureStore.setItemAsync(key, value, options),
  remove: (key) => SecureStore.deleteItemAsync(key, options),
}, (scope) => Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, scope), () => Crypto.randomUUID());
const unsupported: PendingStorage = {
  load: async () => { throw new Error('보안 저장소를 지원하지 않습니다.'); },
  save: async () => { throw new Error('보안 저장소를 지원하지 않습니다.'); },
  complete: async () => { throw new Error('보안 저장소를 지원하지 않습니다.'); },
};
export const chatPendingStorage = Platform.OS === 'web' ? unsupported : nativeStorage;

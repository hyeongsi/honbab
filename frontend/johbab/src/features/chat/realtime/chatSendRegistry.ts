import { ChatSendStore } from './chatSendStore';
import { chatPendingStorage } from './securePendingStorage';
export const chatSendStore = new ChatSendStore(chatPendingStorage);

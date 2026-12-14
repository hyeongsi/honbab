import { useState } from 'react';
import { useRouter } from 'expo-router';
import { Image, ScrollView, StyleSheet, View } from 'react-native';

import { AppText, Chip, ScreenHeader } from '../../../common/components';
import { ChatListItem } from '../../../common/components/patterns';
import { primitive, semantic } from '../../../common/theme/tokens';
import { AppScreen } from '../../../common/components/AppScreen';
import { usePreviewNotice } from '../../../common/components/usePreviewNotice';

// 인물 이미지는 원본 참조 이미지에서 보여주는 검수용 예시입니다.
const referenceImage = require('../../../../assets/chat-reference.png');
const filters = ['전체', '예정된 식사', '지난 대화'] as const;
type Filter = typeof filters[number];
const sampleChats = [
  { id: '1', offset: 242, title: '오늘 저녁 한식 모임 (3명)', time: '15:42', preview: '지우님: 그럼 18시 30분에 그쪽에서 만날까요?', category: '예정된 식사' },
  { id: '2', offset: 357, title: '내일 점심 파스타 (4명)', time: '11:08', preview: '민서님: 메뉴는 파스타로 결정할까요?', category: '예정된 식사' },
  { id: '3', offset: 479, title: '수요일 저녁 분식 (3명)', time: '어제', preview: '도윤님: 시간은 18시로 확정해도 괜찮을까요?', category: '지난 대화' },
  { id: '4', offset: 599, title: '토요일 브런치 (4명)', time: '월', preview: '하린님: 그럼 토요일 10시 30분에 뵐게요! 😊', category: '지난 대화' },
];

export default function ChatScreen() {
  const router = useRouter();
  const [filter, setFilter] = useState<Filter>('전체');
  const { message, setMessage } = usePreviewNotice();
  const chats = filter === '전체' ? sampleChats : sampleChats.filter((chat) => chat.category === filter);

  return <AppScreen activeRoute="chat" notice={message} onDismissNotice={() => setMessage('')}>
      <ScreenHeader title="채팅" subtitle={'확정된 식사 일정에 대해\n메이트들과 대화해요.'}/>
      <ScrollView style={styles.scroll} contentContainerStyle={styles.content}>
        <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={styles.filters}>
          {filters.map((item) => <Chip key={item} variant="filter" label={item} selected={filter === item} onPress={() => { setFilter(item); setMessage(''); }}/>) }
        </ScrollView>
        <View>{chats.map((chat) => <ChatListItem key={chat.id} title={chat.title} preview={chat.preview} time={chat.time} avatars={[null, null, null]} avatarContent={<Image source={referenceImage} accessible={false} style={[styles.referenceImage, { top: -chat.offset }]}/>} onPress={() => router.push({ pathname: '/conversation/[id]', params: { id: chat.id, title: chat.title } })}/>)}</View>
        <AppText variant="caption" style={styles.note}>화면 확인을 위한 가상 대화와 필터 예시입니다.</AppText>
        
      </ScrollView></AppScreen>;
}

const styles = StyleSheet.create({

  scroll: { flex: 1 },
  content: { paddingHorizontal: primitive.space.x4, paddingTop: primitive.space.x4, paddingBottom: primitive.space.x6, gap: primitive.space.x6 },
  filters: { gap: primitive.space.x2 },
  referenceImage: { position: 'absolute', width: 345, height: 844, left: -15 },
  note: { color: semantic.color.textSecondary },
});

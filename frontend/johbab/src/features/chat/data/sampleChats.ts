// 검수용 채팅 데이터입니다.
export const sampleChats = [
  { id: '1', food: '한식', appointmentTime: '오늘 18:30 ~ 19:30', offset: 242, title: '오늘 저녁 한식 모임 (3명)', time: '15:42', preview: '지우님: 그럼 18시 30분에 그쪽에서 만날까요?', category: '예정된 식사' },
  { id: '2', food: '파스타', appointmentTime: null, offset: 357, title: '내일 점심 파스타 (4명)', time: '11:08', preview: '민서님: 메뉴는 파스타로 결정할까요?', category: '예정된 식사' },
  { id: '3', food: '분식', appointmentTime: null, offset: 479, title: '수요일 저녁 분식 (3명)', time: '어제', preview: '도윤님: 시간은 18시로 확정해도 괜찮을까요?', category: '지난 대화' },
  { id: '4', food: '브런치', appointmentTime: null, offset: 599, title: '토요일 브런치 (4명)', time: '월', preview: '하린님: 그럼 토요일 10시 30분에 뵐게요! 😊', category: '지난 대화' },
] as const;

// 화면 작업을 위한 예시 데이터. 실제 모집 API에 연결된 데이터가 아닙니다.
export const sampleMeals = [
  { id: '1', title: '저녁에 따뜻한 한식 함께해요', time: '오늘 18:30 ~ 19:30', location: '한솔동 일대', food: '한식', participantCount: 2, capacity: 4 },
  { id: '2', title: '점심에 파스타 어때요?', time: '내일 12:00 ~ 13:00', location: '한솔동 일대', food: '양식', participantCount: 1, capacity: 4 },
  { id: '3', title: '가볍게 분식 같이 먹어요!', time: '내일 18:00 ~ 19:00', location: '한솔동 일대', food: '분식', participantCount: 3, capacity: 4 },
] as const;

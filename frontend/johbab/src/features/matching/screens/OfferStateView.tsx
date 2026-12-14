import { AppText, Badge, Button, Card } from '../../../common/components';

export type OfferState = 'expired' | 'conflict' | 'empty' | 'unknown' | 'rejected';
export type OfferAction = 'people' | 'home' | 'offers' | 'existing' | 'check';
export function OfferStateView({ state, data, onAction }: { state: OfferState; data: { time: string; food: string; area: string; meeting: string; existingTime: string }; onAction: (action: OfferAction) => void }) {
  const conditions = <Card><AppText>일시 · {data.time}</AppText><AppText>음식 · {data.food}</AppText><AppText>지역 · {data.area}</AppText><AppText>만남 지점 · {data.meeting}</AppText></Card>;
  switch (state) {
    case 'expired': return <><Badge label="제안 만료" tone="neutral"/><AppText variant="section">식사 제안이 만료됐어요</AppText><AppText>식사 시작 시각까지 수락되지 않았어요.</AppText>{conditions}<Button label="수락 불가 · 만료" disabled/><Button label="다른 사람 찾기" variant="secondary" onPress={() => onAction('people')}/></>;
    case 'conflict': return <><Badge label="확정 불가 · 시간 충돌" tone="warning"/><AppText variant="section">시간이 겹치는 약속이 있어요</AppText><Card><AppText>내 기존 약속 · {data.existingTime}</AppText><AppText>받은 제안 · {data.time}</AppText></Card><AppText>이번 제안은 확정되지 않았고 다른 종료 사유가 없다면 응답 대기 상태예요.</AppText><Button label="내 기존 약속 확인" onPress={() => onAction('existing')}/><Button label="제안 내역으로 돌아가기" variant="secondary" onPress={() => onAction('offers')}/></>;
    case 'empty': return <><AppText variant="section">지금 볼 수 있는 사람이 없어요</AppText><AppText>모집글에서 함께 먹을 식사를 찾아보세요.</AppText><Button label="모집글 보기" onPress={() => onAction('home')}/><Button label="내 제안 확인" variant="secondary" onPress={() => onAction('offers')}/></>;
    case 'unknown': return <><AppText variant="section">제안 전송 결과를 확인해 주세요</AppText><AppText accessibilityRole="alert">제안이 전송됐는지 아직 확인하지 못했어요.</AppText>{conditions}<AppText>다시 보내기 전에 전송 결과부터 확인해 주세요.</AppText><Button label="제안 결과 확인" onPress={() => onAction('check')}/></>;
    case 'rejected': return <><AppText variant="section">제안 내역</AppText><Card><Badge label="거절됨" tone="neutral"/><AppText variant="bodyStrong">보낸 식사 제안</AppText><AppText>{data.time} · {data.food}</AppText><AppText>상대가 제안을 거절했어요.</AppText><AppText variant="caption">거절된 시점부터 3일이 지나면 같은 상대에게 다시 제안할 수 있어요.</AppText></Card><Button label="사람 찾기로 돌아가기" onPress={() => onAction('people')}/></>;
  }
}


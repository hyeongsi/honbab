import { AppText, Badge, Button, Card } from '../../../common/components';
import { DataState } from '../../../common/components/DataState';
import { semantic } from '../../../common/theme/tokens';

export type RecruitmentState = 'closed' | 'expired' | 'owner-expired' | 'vacancy' | 'reopened' | 'conflict' | 'owner-conflict' | 'loading' | 'error' | 'sending' | 'unknown' | 'not-received';
export type RecruitmentAction = 'home' | 'reopen' | 'detail' | 'existing' | 'retry' | 'check' | 'edit';
export type RecruitmentStateData = { title: string; time: string; food: string; area: string; applicant?: string; memo?: string; existingTime?: string };

export function RecruitmentStateView({ state, data, onAction }: { state: RecruitmentState; data: RecruitmentStateData; onAction: (action: RecruitmentAction) => void }) {
  const summary = <Card><AppText variant="bodyStrong">{data.title}</AppText><AppText>{data.time} · {data.food}</AppText><AppText>{data.area} · 모집 분류</AppText></Card>;
  switch (state) {
    case 'loading': return <DataState state="loading" title="모집글을 불러오고 있어요."/>;
    case 'error': return <DataState state="error" title="모집글을 불러오지 못했어요." description="잠시 후 다시 시도해 주세요." actionLabel="다시 시도" onAction={() => onAction('retry')}/>;
    case 'sending': return <><AppText variant="section">참여 신청</AppText>{summary}<DataState state="loading" title="참여 신청을 처리하고 있어요."/><Button label="신청 처리 중" disabled/></>;
    case 'unknown': return <><AppText variant="section">신청 결과를 확인해 주세요</AppText><AppText accessibilityRole="alert">신청이 접수됐는지 아직 확인하지 못했어요.</AppText><Card><AppText variant="bodyStrong">입력한 메모</AppText><AppText>{data.memo || '없음'}</AppText></Card><AppText>다시 보내기 전에 신청 결과를 먼저 확인해 주세요.</AppText><Button label="신청 결과 확인" onPress={() => onAction('check')}/></>;
    case 'not-received': return <><AppText variant="section">아직 신청이 접수되지 않았어요</AppText><AppText>신청 내역을 확인한 결과, 이 신청은 접수되지 않았어요.</AppText><Card><AppText variant="bodyStrong">입력한 메모</AppText><AppText>{data.memo || '없음'}</AppText></Card><Button label="입력 내용 확인하고 다시 신청" onPress={() => onAction('edit')}/></>;
    case 'closed': return <><Badge label="모집 마감" tone="neutral"/><AppText variant="section">{data.title}</AppText><Card><AppText>{data.time} · {data.food}</AppText><AppText>{data.area} · 모집 분류</AppText></Card><AppText>정원이 차서 더는 신청할 수 없어요.</AppText><Button label="모집 마감" disabled/><Button label="다른 모집글 보기" variant="secondary" onPress={() => onAction('home')}/></>;
    case 'expired': return <><Badge label="신청 만료" tone="neutral"/><AppText variant="section">참여 신청이 만료됐어요</AppText><AppText>식사 시작 시각까지 승인되지 않았어요.</AppText>{summary}<AppText>이 신청으로는 약속이 확정되거나 채팅이 열리지 않아요.</AppText><Button label="다른 모집글 보기" onPress={() => onAction('home')}/></>;
    case 'owner-expired': return <><AppText variant="section">신청자 관리</AppText><Card><Badge label="신청 만료" tone="neutral"/><AppText variant="bodyStrong">{data.applicant || '신청자'}</AppText><AppText>{data.memo || '소개 메모 없음'}</AppText><AppText>식사 시작 시각이 지나 이 신청은 승인할 수 없어요.</AppText></Card><Button label="승인 불가 · 만료" disabled/></>;
    case 'vacancy': return <><Badge label="모집 마감 · 빈자리 있음" tone="neutral"/><AppText variant="section">모집 관리</AppText><AppText>식사 시작 전 참여 취소로 빈자리가 생겼어요.</AppText>{summary}<AppText>다시 모집하려면 직접 모집을 재개해 주세요.</AppText><Button label="모집 재개하기" onPress={() => onAction('reopen')}/></>;
    case 'reopened': return <><Badge label="모집 중" tone="accent"/><AppText variant="section">모집을 재개했어요</AppText><AppText>새로운 참여 신청을 받을 수 있어요. 신청자를 확인한 뒤 승인해 주세요.</AppText><AppText variant="caption" style={{ color: semantic.color.textSecondary }}>종료된 신청은 자동으로 복원되지 않아요.</AppText><Button label="모집글 보기" onPress={() => onAction('detail')}/></>;
    case 'conflict': return <><Badge label="약속 확정 불가" tone="warning"/><AppText variant="section">시간이 겹치는 약속이 있어요</AppText><Card><AppText>내 기존 약속 · {data.existingTime || '시간 정보 없음'}</AppText><AppText>새 약속 · {data.time}</AppText></Card><AppText>이번 참여는 확정되지 않았고 다른 종료 사유가 없다면 신청은 대기 상태예요.</AppText><Button label="내 기존 약속 확인" onPress={() => onAction('existing')}/><Button label="다른 모집글 보기" variant="secondary" onPress={() => onAction('home')}/></>;
    case 'owner-conflict': return <><AppText variant="section">신청자 관리</AppText><Card><AppText variant="bodyStrong">{data.applicant || '신청자'}</AppText><Badge label="승인 불가" tone="neutral"/><AppText accessibilityRole="alert">현재 이 신청을 승인할 수 없어요.</AppText><AppText>신청은 다른 종료 사유가 없다면 대기 상태로 유지돼요.</AppText></Card></>;
  }
}


import { AppText, Badge, Button, Card, Input } from '../../../common/components';

export const conversationStates = ['active', 'cancelled-group', 'cancelled-direct', 'blocked-direct', 'cancelled-all', 'change-pending', 'change-applied', 'loading', 'error'] as const;
export type ConversationState = typeof conversationStates[number];
export type ConversationAction = 'appointment' | 'report' | 'retry' | 'send';

type Props = {
  state: ConversationState;
  title: string;
  message: string;
  input: string;
  onInputChange: (value: string) => void;
  onAction: (action: ConversationAction) => void;
  part?: 'body' | 'composer' | 'all';
};

/** The server remains responsible for access and message visibility. */
export function ConversationStateView({ state, title, message, input, onInputChange, onAction, part = 'all' }: Props) {
  if (state === 'loading') return part === 'composer' ? null : <><AppText variant="section">대화를 불러오는 중이에요</AppText><AppText>잠시만 기다려 주세요.</AppText></>;
  if (state === 'error') return part === 'composer' ? null : <><AppText variant="section">대화를 불러오지 못했어요</AppText><AppText accessibilityRole="alert">연결을 확인하고 다시 시도해 주세요.</AppText><Button label="다시 시도" onPress={() => onAction('retry')}/></>;
  const readOnly = ['cancelled-group', 'cancelled-direct', 'blocked-direct', 'cancelled-all'].includes(state);
  const notices: Partial<Record<ConversationState, string>> = {
    'cancelled-group': '참여 취소 전의 대화만 볼 수 있어요. 새 메시지는 보낼 수 없어요.',
    'cancelled-direct': '취소 전의 대화만 볼 수 있어요. 새 메시지는 보낼 수 없어요.',
    'blocked-direct': '이전 대화는 볼 수 있지만 메시지를 보낼 수 없어요.',
    'cancelled-all': '취소된 약속의 대화는 읽기 전용이에요.',
    'change-pending': '식사 조건 변경 응답을 기다리고 있어요. 확정 전까지 기존 조건이 유지돼요.',
    'change-applied': '식사 조건 변경이 적용됐어요. 약속 정보를 확인해 주세요.',
  };
  return <>
    {part !== 'composer' && <><Card><Badge label={readOnly ? '읽기 전용' : '확정 약속'} tone={readOnly ? 'neutral' : 'accent'}/><AppText variant="bodyStrong">{title}</AppText><Button label="약속 정보 보기" variant="secondary" onPress={() => onAction('appointment')}/></Card>
      {!!notices[state] && <AppText accessibilityLiveRegion="polite">{notices[state]}</AppText>}
      <Card><AppText variant="caption">참여자 · 가상 예시</AppText><AppText>{message}</AppText></Card>
      <Button label="참여자 신고" variant="secondary" onPress={() => onAction('report')}/></>}
    {part !== 'body' && <><Input label="메시지" value={input} onChangeText={onInputChange} placeholder={readOnly ? '읽기 전용 대화입니다' : '메시지 입력'} editable={!readOnly}/><Button label="보내기" disabled={readOnly || !input.trim()} onPress={() => onAction('send')}/></>}
  </>;
}

import { useState } from 'react';
import { AppText, Badge, Button, Card, Tab, Tabs } from '../../../common/components';
import { ConfirmDialog } from '../../../common/components/ConfirmDialog';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

type Section = '받은 제안' | '보낸 제안';
type Detail = 'incoming' | 'sent' | null;
type Action = 'reject' | 'cancel' | null;

export default function OffersScreen() {
  const [section, setSection] = useState<Section>('받은 제안');
  const [detail, setDetail] = useState<Detail>(null);
  const [action, setAction] = useState<Action>(null);
  const [message, setMessage] = useState('');
  const onBack = () => { setDetail(null); setMessage(''); };
  return <Subscreen title={detail ? '제안 상세' : '제안 내역'} onBack={detail ? onBack : undefined}>
    {!detail ? <>
      <Tabs>{(['받은 제안', '보낸 제안'] as const).map((item) => <Tab key={item} label={item} selected={section === item} onPress={() => { setSection(item); setMessage(''); }}/>)}</Tabs>
      <AppText variant="section">{section}</AppText>
      <Card><Badge label={section === '받은 제안' ? '수락 대기' : '응답 대기'} tone="accent"/><AppText variant="bodyStrong">{section === '받은 제안' ? '제안자 C의 식사 제안' : '지우님에게 보낸 식사 제안'}</AppText><AppText>내일 12:30 ~ 13:30 · 일식</AppText><AppText>한솔동 · 만남 지점 예시</AppText></Card>
      <Button label="제안 조건 확인" onPress={() => setDetail(section === '받은 제안' ? 'incoming' : 'sent')}/>
      <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 예시이며 실제 제안 내역이 아닙니다.</AppText>
    </> : <>
      <Badge label={detail === 'incoming' ? '수락 대기' : '응답 대기'} tone="accent"/>
      <AppText variant="section">{detail === 'incoming' ? '제안자 C의 식사 제안' : '지우님에게 보낸 제안'}</AppText>
      <Card><AppText>일시 · 내일 12:30 ~ 13:30</AppText><AppText>음식 · 일식</AppText><AppText>지역 · 한솔동</AppText><AppText>만남 지점 · 역 출구 앞</AppText></Card>
      <AppText>{detail === 'incoming' ? '수락하면 이 조건으로 바로 약속이 확정돼요.' : '식사 시작 시각까지 수락되지 않으면 제안이 만료돼요. 수락 전에는 채팅할 수 없어요.'}</AppText>
      {detail === 'incoming' ? <><Button label="수락하고 약속 확정" onPress={() => setMessage('처리 기능이 아직 연결되지 않아 변경되지 않았습니다.')}/><Button label="제안 거절" variant="secondary" onPress={() => setAction('reject')}/></> : <Button label="보낸 제안 취소" variant="secondary" onPress={() => setAction('cancel')}/>}
      {!!message && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{message}</AppText>}
      <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>가상 제안입니다. 실제 데이터와 응답 처리는 연결되지 않았습니다.</AppText>
    </>}
    <ConfirmDialog visible={action !== null} title={action === 'reject' ? '제안을 거절할까요?' : '보낸 제안을 취소할까요?'} confirmLabel="확인" onCancel={() => setAction(null)} onConfirm={() => { setAction(null); setMessage('처리 기능이 아직 연결되지 않아 변경되지 않았습니다.'); }}>
      {action === 'reject' ? '이 식사 제안을 거절해요.' : '응답 대기 중인 제안을 취소해요.'}
    </ConfirmDialog>
  </Subscreen>;
}


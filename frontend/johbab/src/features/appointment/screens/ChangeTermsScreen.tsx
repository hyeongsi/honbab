import { useState } from 'react';
import { useLocalSearchParams, useRouter } from 'expo-router';
import { AppText, Button, Card, Input } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';
import { isFutureMealPeriod } from '../../../common/utils/mealDateTime';
import { useChatSession } from '../../chat/realtime/ChatSessionContext';
import { LiveOfferChangeTerms } from './LiveOfferChangeTerms';

type Fields = { startDate: string; startTime: string; endDate: string; endTime: string; food: string };
const initial: Fields = { startDate: '', startTime: '', endDate: '', endTime: '', food: '' };

export default function ChangeTermsScreen() {
  const { source, appointmentId } = useLocalSearchParams<{ source?: string; appointmentId?: string }>();
  const session = useChatSession();
  if (source === 'offer') {
    if (!session || !appointmentId || !/^[1-9]\d*$/.test(appointmentId)) return <Subscreen title="식사 조건 변경"><AppText>로그인과 약속 정보를 확인해 주세요.</AppText></Subscreen>;
    return <LiveOfferChangeTerms key={`${session.accountId}:${session.apiBaseUrl}:${appointmentId}`} session={session} appointmentId={appointmentId}/>;
  }
  return <PreviewChangeTermsScreen/>;
}
function PreviewChangeTermsScreen() {
  const router = useRouter();
  const [fields, setFields] = useState(initial);
  const [review, setReview] = useState(false);
  const [notice, setNotice] = useState('');
  const change = (name: keyof Fields) => (value: string) => { setFields((current) => ({ ...current, [name]: value })); setNotice(''); };
  const validate = () => {
    if (!Object.values(fields).every((value) => value.trim())) { setNotice('필수 항목을 모두 입력해 주세요.'); return false; }
    if (!isFutureMealPeriod(fields)) { setNotice('미래의 시작 시간과 그보다 늦은 종료 시간을 입력해 주세요.'); return false; }
    setNotice(''); return true;
  };
  return <Subscreen title={review ? '변경 제안 확인' : '식사 조건 변경'} onBack={review ? () => { setReview(false); setNotice(''); } : undefined}>
    <AppText variant="section">{review ? '변경 조건을 확인해 주세요' : '식사 조건 변경'}</AppText>
    <Card><AppText variant="bodyStrong">현재 약속 · 예시</AppText><AppText>오늘 18:30 ~ 19:30 · 한식</AppText></Card>
    {review ? <>
      <Card><AppText variant="bodyStrong">변경 제안</AppText><AppText>{fields.startDate} {fields.startTime} ~ {fields.endDate} {fields.endTime}</AppText><AppText>{fields.food}</AppText></Card>
      <AppText>확정 참여자 모두 동의하기 전까지 기존 조건이 유지돼요. 변경을 거절하거나 응답 기한까지 응답하지 않으면 참여가 취소될 수 있어요.</AppText>
      <Button label="변경 제안 보내기" onPress={() => setNotice('변경 제안 기능이 연결되지 않아 전송되지 않았습니다.')}/><Button label="수정하기" variant="secondary" onPress={() => setReview(false)}/>
    </> : <>
      <Input label="변경 시작 날짜 · 필수 (YYYY-MM-DD)" value={fields.startDate} onChangeText={change('startDate')}/><Input label="변경 시작 시간 · 필수 (HH:mm)" value={fields.startTime} onChangeText={change('startTime')}/>
      <Input label="변경 종료 날짜 · 필수 (YYYY-MM-DD)" value={fields.endDate} onChangeText={change('endDate')}/><Input label="변경 종료 시간 · 필수 (HH:mm)" value={fields.endTime} onChangeText={change('endTime')}/>
      <AppText variant="caption">시작을 바꾸면 종료 날짜와 시간도 확인해 주세요.</AppText>
      <Input label="변경 음식 · 필수" value={fields.food} onChangeText={change('food')}/>
      <AppText>확정 참여자에게 변경을 제안하고 모두 동의하면 적용돼요.</AppText>
      <Button label="내 약속 충돌 확인" variant="secondary" onPress={() => { if (validate()) router.push({ pathname: '/appointment-conflicts', params: { startAt: fields.startDate + ' ' + fields.startTime, endAt: fields.endDate + ' ' + fields.endTime } }); }}/>
      <Button label="변경 내용 확인" onPress={() => { if (validate()) setReview(true); }}/>
    </>}
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 예시입니다. 실제 조건 변경·참여자 동의와 알림은 연결되지 않았습니다.</AppText>
  </Subscreen>;
}

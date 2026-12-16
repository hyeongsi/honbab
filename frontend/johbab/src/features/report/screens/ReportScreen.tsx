import { useState } from 'react';
import { useLocalSearchParams } from 'expo-router';
import { AppText, Button, Card, Chip, Input } from '../../../common/components';
import { Subscreen } from '../../../common/components/Subscreen';
import { semantic } from '../../../common/theme/tokens';

const reasons = ['욕설·괴롭힘', '성적 불쾌감·성희롱', '광고·스팸', '약속 불이행·노쇼', '기타'];

export default function ReportScreen() {
  const { target } = useLocalSearchParams<{ target?: string }>();
  const [reason, setReason] = useState('');
  const [description, setDescription] = useState('');
  const [review, setReview] = useState(false);
  const [notice, setNotice] = useState('');
  const editReport = () => { setReview(false); setNotice(''); };
  return <Subscreen title={review ? '신고 내용 확인' : '이용자 신고'} onBack={review ? editReport : undefined}>
    <AppText variant="section">{review ? '신고 내용을 확인해 주세요' : '이용자 신고'}</AppText>
    <AppText>신고 대상 · {target || '가상 이용자'}</AppText>
    {review ? <>
      <Card><AppText>사유 · {reason}</AppText><AppText>추가 설명 · {description.trim() || '없음'}</AppText><AppText>이미지 · 첨부 없음</AppText></Card>
      <AppText>신고와 차단은 별개예요. 신고만으로 상대가 자동 차단되지 않아요.</AppText>
      <Button label="내용 수정" variant="secondary" onPress={editReport}/>
      <Button label="신고 접수" onPress={() => setNotice('신고 기능이 아직 연결되지 않아 접수되지 않았습니다.')}/>
    </> : <>
      <AppText variant="label">신고 사유 · 필수</AppText>
      {reasons.map((item) => <Chip key={item} label={item} selected={reason === item} onPress={() => { setReason(item); setNotice(''); }}/>) }
      <Input label="추가 설명 · 선택" value={description} onChangeText={setDescription} multiline/>
      <AppText>이미지 자료 · 선택</AppText><Button label="이미지 선택 · 준비 중" variant="secondary" disabled/>
      <AppText variant="caption">이미지 없이도 신고할 수 있어요. 신고와 차단은 별개예요.</AppText>
      <Button label="신고 내용 확인" onPress={() => { if (!reason) { setNotice('신고 사유를 선택해 주세요.'); return; } setNotice(''); setReview(true); }}/>
    </>}
    {!!notice && <AppText accessibilityLiveRegion="polite" style={{ color: semantic.color.textSecondary }}>{notice}</AppText>}
    <AppText variant="caption" style={{ color: semantic.color.textSecondary }}>검수용 예시이며 실제 신고를 전송하거나 차단하지 않습니다.</AppText>
  </Subscreen>;
}

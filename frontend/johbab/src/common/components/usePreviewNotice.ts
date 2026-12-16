import { useState } from 'react';
import { Alert, Platform } from 'react-native';

// 기본 화면의 가상 데이터에서 연결되지 않은 동작을 안내합니다.
export function usePreviewNotice() {
  const [message, setMessage] = useState('');
  const unavailable = () => {
    if (Platform.OS === 'web') setMessage('아직 연결되지 않은 기능입니다.');
    else Alert.alert('준비 중', '아직 연결되지 않은 기능입니다.');
  };
  return { message, setMessage, unavailable };
}

import { useEffect } from 'react';
import { AppState } from 'react-native';

import { reportAppOpenOncePerDay } from './app-open-report-service';

/** 앱 시작·앞으로 올 때 열림 보고 (루트 레이아웃에 1번, #354). 같은 날 중복은 서비스가 거름 */
export function AppOpenReportEffect() {
  useEffect(() => {
    void reportAppOpenOncePerDay();
    const subscription = AppState.addEventListener('change', (appStateStatus) => {
      if (appStateStatus === 'active') void reportAppOpenOncePerDay();
    });
    return () => subscription.remove();
  }, []);
  return null;
}

import { router } from 'expo-router';

import { APP_ROUTES } from './app-routes';

/** 프로필 탭으로 (위에 쌓인 설정·확인 화면을 닫음) */
export function goToProfile(): void {
  router.dismissTo(APP_ROUTES.profile);
}

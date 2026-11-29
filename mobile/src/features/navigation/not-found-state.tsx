import { router } from 'expo-router';

import { SbEmptyState } from '@/design';

import { goBackOrHome, goHome } from './go-back-or-home';

interface NotFoundStateProps {
  /** 무엇을 못 찾았는지 (예: 소식을 찾지 못했어요) */
  title: string;
  description: string;
  errorCode: string;
}

/**
 * 찾지 못함 화면 (#139): 오류 화면과 달리 다시 시도 없음 (404 는 다시 불러도 같음) > 돌아가기 + 홈으로 + 에러 코드
 * 주소·알림으로 바로 열어 돌아갈 화면이 없으면 홈으로 하나만
 */
export function NotFoundState({ title, description, errorCode }: NotFoundStateProps) {
  const canGoBack = router.canGoBack();
  return (
    <SbEmptyState
      title={title}
      description={description}
      illustration="notFound"
      actionLabel={canGoBack ? '돌아가기' : '홈으로'}
      onActionPress={canGoBack ? goBackOrHome : goHome}
      secondaryActionLabel={canGoBack ? '홈으로' : undefined}
      onSecondaryActionPress={canGoBack ? goHome : undefined}
      errorCode={errorCode}
    />
  );
}

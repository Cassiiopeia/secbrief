import { usePathname } from 'expo-router';
import { useEffect, useRef } from 'react';

import { isReturnFromArticle } from './store-review-decision';
import { rememberFirstOpenedOn, requestStoreReviewIfEligible } from './store-review-service';

// 목록으로 돌아온 화면 전환이 끝난 뒤 묻기 (밀리초)
const REQUEST_WAIT_MILLISECONDS = 1200;

/** 첫 실행 날짜 기록, 기사를 읽고 목록으로 돌아오면 평점 요청 시도 (루트 레이아웃에 1번, #345) */
export function StoreReviewEffect() {
  const pathname = usePathname();
  const previousPathRef = useRef(pathname);

  // 첫 실행 날짜 (앱 시작 때 1번, 평점 요청의 기준일)
  useEffect(() => {
    void rememberFirstOpenedOn();
  }, []);

  useEffect(() => {
    const previousPath = previousPathRef.current;
    previousPathRef.current = pathname;
    if (!isReturnFromArticle(previousPath, pathname)) return;
    // 기다리는 동안 다른 화면으로 가면 취소
    const requestTimer = setTimeout(() => void requestStoreReviewIfEligible(), REQUEST_WAIT_MILLISECONDS);
    return () => clearTimeout(requestTimer);
  }, [pathname]);

  return null;
}

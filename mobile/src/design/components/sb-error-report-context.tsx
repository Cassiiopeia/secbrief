import { createContext, type ReactNode, useContext } from 'react';

/** 오류 신고 처리 (앱이 줌, #149): 에러 코드를 받아 의견 보내기 화면을 엶 */
export type SbErrorReportHandler = (errorCode: string) => void;

const SbErrorReportContext = createContext<SbErrorReportHandler | undefined>(undefined);

/** 오류 화면 "이 문제 알리기" 연결: 루트 레이아웃이 감쌈 (디자인 시스템은 화면 이동을 모름) */
export function SbErrorReportProvider({ onReportError, children }: { onReportError: SbErrorReportHandler; children: ReactNode }) {
  return <SbErrorReportContext.Provider value={onReportError}>{children}</SbErrorReportContext.Provider>;
}

/** 오류 신고 처리 (감싸지 않은 곳에서는 undefined: 링크를 숨김) */
export function useSbErrorReport(): SbErrorReportHandler | undefined {
  return useContext(SbErrorReportContext);
}

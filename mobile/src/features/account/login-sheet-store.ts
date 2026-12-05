/**
 * 로그인 시트 열림 상태 (앱 전체 하나, #127): 더보기 로그인 버튼(signIn)과 로그인 안내(prompt)가 같은 시트를 씀
 * 시트 그리기는 루트의 LoginSheetHost 한 곳
 */
import { useSyncExternalStore } from 'react';

/** signIn 로그인 버튼으로 엶, prompt 저장 N건째·관심 기술 저장 직후 안내 */
export type LoginSheetMode = 'signIn' | 'prompt';

type LoginSheetListener = () => void;

let openedLoginSheetMode: LoginSheetMode | undefined;
const loginSheetListeners = new Set<LoginSheetListener>();

export function openLoginSheet(mode: LoginSheetMode): void {
  openedLoginSheetMode = mode;
  loginSheetListeners.forEach((listener) => listener());
}

export function closeLoginSheet(): void {
  openedLoginSheetMode = undefined;
  loginSheetListeners.forEach((listener) => listener());
}

/** 열린 시트 종류 (닫힘 > undefined) */
export function useOpenedLoginSheetMode(): LoginSheetMode | undefined {
  return useSyncExternalStore(subscribeLoginSheet, readOpenedLoginSheetMode, readOpenedLoginSheetMode);
}

function readOpenedLoginSheetMode(): LoginSheetMode | undefined {
  return openedLoginSheetMode;
}

function subscribeLoginSheet(listener: LoginSheetListener): () => void {
  loginSheetListeners.add(listener);
  return () => loginSheetListeners.delete(listener);
}

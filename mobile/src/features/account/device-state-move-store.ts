/**
 * 옮기기 시트 열림 상태 (앱 전체 하나, #239): 로그인 흐름이 열고 루트의 DeviceStateMoveSheetHost 가 그림
 */
import { useSyncExternalStore } from 'react';

import type { AccountSyncedState } from '@/data/models/account';

import type { DeviceStateMoveLine } from './device-state-move';

/** 옮기기 질문 1건: 첫 계정 여부(제목·거절 처리), 보일 줄, 그때의 기기 값과 계정 값 */
export interface DeviceStateMoveQuestion {
  isFirstAccount: boolean;
  lines: DeviceStateMoveLine[];
  deviceState: AccountSyncedState;
}

type MoveQuestionListener = () => void;

let openedMoveQuestion: DeviceStateMoveQuestion | undefined;
const moveQuestionListeners = new Set<MoveQuestionListener>();

export function openDeviceStateMoveSheet(question: DeviceStateMoveQuestion): void {
  openedMoveQuestion = question;
  moveQuestionListeners.forEach((listener) => listener());
}

export function closeDeviceStateMoveSheet(): void {
  openedMoveQuestion = undefined;
  moveQuestionListeners.forEach((listener) => listener());
}

export function readOpenedDeviceStateMoveQuestion(): DeviceStateMoveQuestion | undefined {
  return openedMoveQuestion;
}

export function useOpenedDeviceStateMoveQuestion(): DeviceStateMoveQuestion | undefined {
  return useSyncExternalStore(subscribeMoveQuestion, readOpenedDeviceStateMoveQuestion, readOpenedDeviceStateMoveQuestion);
}

function subscribeMoveQuestion(listener: MoveQuestionListener): () => void {
  moveQuestionListeners.add(listener);
  return () => moveQuestionListeners.delete(listener);
}

/**
 * 움직임 토큰·동작 줄이기 규칙: 지속시간 범위, 순차 등장 지연, 동작 줄이기면 0
 */
import * as fs from 'fs';
import * as path from 'path';

import {
  sbDuration,
  sbEasing,
  sbLoopDuration,
  sbMotion,
  sbSpring,
  shouldStaggerListItem,
  toSbFadeMilliseconds,
  toSbMotionMilliseconds,
  toSbStaggerDelayMilliseconds,
} from '../../src/design/tokens/sb-motion';

// 곡선 함수만 쓰는 토큰 파일이라 Reanimated 네이티브 초기화 없이 Easing 만 흉내 냄
jest.mock('react-native-reanimated', () => {
  // 곡선마다 다른 함수 (같은 곡선인지 참조로 비교할 수 있게)
  const toCurve = () => (progress: number) => progress;
  return { Easing: { in: toCurve, out: toCurve, inOut: toCurve, cubic: toCurve(), quad: toCurve() } };
});

// 한 번 움직이는 전환의 허용 범위 (밀리초): 너무 짧으면 안 보이고, 길면 느리게 느껴짐
const MINIMUM_TRANSITION_MILLISECONDS = 100;
const MAXIMUM_TRANSITION_MILLISECONDS = 800;

describe('움직임 토큰', () => {
  test('한 번 움직이는 전환은 100~800ms 안이다', () => {
    const transitionMilliseconds = [
      sbMotion.entranceMilliseconds,
      sbMotion.pressMilliseconds,
      sbMotion.imageFadeMilliseconds,
      sbMotion.countUpMilliseconds,
      sbMotion.barGrowMilliseconds,
      sbMotion.tabSwitchMilliseconds,
      sbMotion.revealMilliseconds,
      sbMotion.concealMilliseconds,
      sbMotion.dotHideMilliseconds,
      sbMotion.toastHideMilliseconds,
    ];
    for (const milliseconds of transitionMilliseconds) {
      expect(milliseconds).toBeGreaterThanOrEqual(MINIMUM_TRANSITION_MILLISECONDS);
      expect(milliseconds).toBeLessThanOrEqual(MAXIMUM_TRANSITION_MILLISECONDS);
    }
  });

  test('사라짐은 나타남보다 빠르다 (떠나는 것은 짧게)', () => {
    expect(sbMotion.concealMilliseconds).toBeLessThan(sbMotion.revealMilliseconds);
    expect(sbMotion.toastHideMilliseconds).toBeLessThan(sbMotion.toastVisibleMilliseconds);
  });

  test('스프링은 멈추는 값이다 (감쇠·강성·질량 모두 양수)', () => {
    for (const spring of [sbMotion.pressReleaseSpring, sbMotion.tabIndicatorSpring, sbMotion.illustrationSpring, sbMotion.dotPopSpring, sbMotion.toastSpring]) {
      expect(spring.damping).toBeGreaterThan(0);
      expect(spring.stiffness).toBeGreaterThan(0);
      expect(spring.mass).toBeGreaterThan(0);
    }
  });

  test('누름·그림 시작 크기는 1 보다 살짝 작다 (0.8 이상)', () => {
    for (const scale of [sbMotion.pressScale, sbMotion.illustrationStartScale]) {
      expect(scale).toBeGreaterThanOrEqual(0.8);
      expect(scale).toBeLessThan(1);
    }
  });
});

describe('동작 줄이기', () => {
  test('켜져 있으면 지속시간 0, 꺼져 있으면 그대로', () => {
    expect(toSbMotionMilliseconds(sbMotion.revealMilliseconds, true)).toBe(0);
    expect(toSbMotionMilliseconds(sbMotion.revealMilliseconds, false)).toBe(sbMotion.revealMilliseconds);
  });

  test('켜져 있으면 순차 지연 0', () => {
    expect(toSbStaggerDelayMilliseconds(5, true)).toBe(0);
  });
});

describe('순차 등장', () => {
  test('순번 x 순차 지연, 음수 순번은 0', () => {
    expect(toSbStaggerDelayMilliseconds(0, false)).toBe(0);
    expect(toSbStaggerDelayMilliseconds(3, false)).toBe(3 * sbMotion.entranceStaggerMilliseconds);
    expect(toSbStaggerDelayMilliseconds(-1, false)).toBe(0);
  });

  test('목록은 앞쪽 몇 건만 순차 등장 (긴 목록 스크롤 중 늦게 뜨지 않게)', () => {
    expect(shouldStaggerListItem(0)).toBe(true);
    expect(shouldStaggerListItem(sbMotion.entranceListItemCount - 1)).toBe(true);
    expect(shouldStaggerListItem(sbMotion.entranceListItemCount)).toBe(false);
    expect(shouldStaggerListItem(-1)).toBe(false);
  });
});

// 단계 밖 숫자를 써도 되는 쓰임 (머무는 시간·지연 간격이라 움직임 길이가 아님): 이름 > 이유
const NON_STEP_MILLISECONDS: Record<string, string> = {
  entranceStaggerMilliseconds: '항목 사이 지연 간격',
  toastVisibleMilliseconds: '알림 막대가 머무는 시간',
  toastWithActionVisibleMilliseconds: '동작 버튼 있는 알림 막대가 머무는 시간',
};
// 순차 등장 마지막 항목이 출발하는 시각 한도 (밀리초)
const MAXIMUM_STAGGER_SPAN_MILLISECONDS = 480;
const motionEntries = Object.entries(sbMotion);

describe('움직임 토큰 2판 (#140)', () => {
  test('지속시간 5단계는 instant 0 < micro < short < medium < emphasis', () => {
    expect(Object.values(sbDuration)).toEqual([0, 120, 180, 280, 700]);
  });

  test('쓰임별 지속시간은 5단계 또는 반복 길이 값만 쓴다 (새 숫자 금지)', () => {
    const allowedMilliseconds: number[] = [...Object.values(sbDuration), ...Object.values(sbLoopDuration)];
    const violations = motionEntries
      .filter(([name]) => name.endsWith('Milliseconds') && !(name in NON_STEP_MILLISECONDS))
      .filter(([, value]) => !allowedMilliseconds.includes(value as number))
      .map(([name]) => name);
    expect(violations).toEqual([]);
  });

  test('쓰임별 스프링은 snappy·gentle·soft 3개 중 하나다', () => {
    const springs = Object.values(sbSpring);
    const violations = motionEntries.filter(([name, value]) => name.endsWith('Spring') && !springs.includes(value as never)).map(([name]) => name);
    expect(violations).toEqual([]);
  });

  test('쓰임별 곡선은 enter·exit·loop 3개 중 하나다', () => {
    const easings = Object.values(sbEasing);
    const violations = motionEntries.filter(([name, value]) => name.endsWith('Easing') && !easings.includes(value as never)).map(([name]) => name);
    expect(violations).toEqual([]);
  });

  test('순차 등장은 항목 사이 40ms, 최대 8건, 마지막 항목 출발 480ms 이하', () => {
    expect(sbMotion.entranceStaggerMilliseconds).toBe(40);
    expect(sbMotion.entranceListItemCount).toBe(8);
    expect(toSbStaggerDelayMilliseconds(sbMotion.entranceListItemCount - 1, false)).toBeLessThanOrEqual(MAXIMUM_STAGGER_SPAN_MILLISECONDS);
  });

  test('동작 줄이기에도 교차(투명도)는 micro 까지 유지, 이동하는 움직임은 0', () => {
    expect(toSbFadeMilliseconds(sbMotion.crossFadeMilliseconds, true)).toBe(sbDuration.micro);
    expect(toSbFadeMilliseconds(sbDuration.medium, true)).toBe(sbDuration.micro);
    expect(toSbFadeMilliseconds(sbDuration.medium, false)).toBe(sbDuration.medium);
    expect(toSbMotionMilliseconds(sbMotion.entranceMilliseconds, true)).toBe(0);
  });
});

describe('반복 움직임은 동작 줄이기를 읽는다 (#140)', () => {
  const componentFolder = path.join(__dirname, '../../src/design/components');
  const componentFiles = fs.readdirSync(componentFolder).filter((fileName) => /\.tsx?$/.test(fileName));

  test('withRepeat 를 쓰는 부품은 useIsMotionReduced 로 멈춘 그림을 고른다', () => {
    const loopingFiles = componentFiles.filter((fileName) => /withRepeat\(/.test(fs.readFileSync(path.join(componentFolder, fileName), 'utf-8')));
    expect(loopingFiles.length).toBeGreaterThan(0);
    const violations = loopingFiles.filter((fileName) => !/useIsMotionReduced\(/.test(fs.readFileSync(path.join(componentFolder, fileName), 'utf-8')));
    expect(violations).toEqual([]);
  });

  test('동작 줄이기를 무시하는 설정(ReduceMotion.Never)이 없다', () => {
    const violations = componentFiles.filter((fileName) => /ReduceMotion\.Never/.test(fs.readFileSync(path.join(componentFolder, fileName), 'utf-8')));
    expect(violations).toEqual([]);
  });
});

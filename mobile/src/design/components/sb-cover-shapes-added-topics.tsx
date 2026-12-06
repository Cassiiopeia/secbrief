import type { ReactNode } from 'react';
import { Circle, G, Line, Path, Rect } from 'react-native-svg';

import { Backdrop, type SbCoverPalette } from './sb-cover-shapes';

// 신규 주제 6개 도형 (#318, 좌표계는 sb-cover-shapes 와 같은 160 x 100)
// 침해 사고 brokenWall, 악성코드 spikeBall, AI 보안 sparkle, 사이버 범죄 hook, 계정·인증 avatar, 암호 기술 dial

// 부서진 벽: 벽돌 4줄 (줄 높이, 벽돌 너비·간격, 홀수 줄은 반 칸 밀림), 가운데 구멍 중심·반지름
const BRICK_ROW_COUNT = 4;
const BRICK_ROW_TOP = 10;
const BRICK_ROW_STEP = 21;
const BRICK_HEIGHT = 17;
const BRICK_WIDTH = 34;
const BRICK_STEP = 38;
const BRICK_COUNT_PER_ROW = 5;
const ODD_ROW_SHIFT = -13;
const WALL_HOLE_CENTER = { x: 80, y: 50 };
const WALL_HOLE_CLEARANCE = 30;

/** 부서진 벽 (침해 사고): 벽돌 사이에 뚫린 구멍과 튀는 벽돌 */
export function BrokenWallShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  const bricks = Array.from({ length: BRICK_ROW_COUNT * BRICK_COUNT_PER_ROW }, (_, brickIndex) => {
    const rowIndex = Math.floor(brickIndex / BRICK_COUNT_PER_ROW);
    const x = 6 + (brickIndex % BRICK_COUNT_PER_ROW) * BRICK_STEP + (rowIndex % 2 === 1 ? ODD_ROW_SHIFT : 0);
    const y = BRICK_ROW_TOP + rowIndex * BRICK_ROW_STEP;
    return { x, y };
  }).filter(
    ({ x, y }) =>
      Math.hypot(x + BRICK_WIDTH / 2 - WALL_HOLE_CENTER.x, y + BRICK_HEIGHT / 2 - WALL_HOLE_CENTER.y) >= WALL_HOLE_CLEARANCE,
  );
  return (
    <G>
      <Backdrop color={palette.back} />
      {bricks.map(({ x, y }) => (
        <Rect key={`${x}-${y}`} x={x} y={y} width={BRICK_WIDTH} height={BRICK_HEIGHT} rx={4} fill={palette.front} />
      ))}
      <Circle cx={WALL_HOLE_CENTER.x} cy={WALL_HOLE_CENTER.y} r={13} fill={palette.mark} />
      <Rect x={96} y={30} width={12} height={9} rx={3} fill={palette.mark} transform="rotate(24 102 34)" />
    </G>
  );
}

// 가시 공: 몸통 반지름, 가시 시작·끝 반지름, 가시 개수
const SPIKE_BODY_RADIUS = 22;
const SPIKE_INNER_RADIUS = 20;
const SPIKE_OUTER_RADIUS = 36;
const SPIKE_COUNT = 10;

/** 가시 공 (악성코드): 가시 끝만 포인트 색인 둥근 공 */
export function SpikeBallShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  const spikeAngles = Array.from({ length: SPIKE_COUNT }, (_, spikeIndex) => (spikeIndex * 2 * Math.PI) / SPIKE_COUNT);
  const toPoint = (angle: number, radius: number) => ({ x: 80 + Math.cos(angle) * radius, y: 50 + Math.sin(angle) * radius });
  return (
    <G>
      <Backdrop color={palette.back} />
      {spikeAngles.map((angle) => {
        const start = toPoint(angle, SPIKE_INNER_RADIUS);
        const end = toPoint(angle, SPIKE_OUTER_RADIUS);
        return (
          <G key={angle}>
            <Line x1={start.x} y1={start.y} x2={end.x} y2={end.y} stroke={palette.front} strokeWidth={6} strokeLinecap="round" />
            <Circle cx={end.x} cy={end.y} r={3.5} fill={palette.mark} />
          </G>
        );
      })}
      <Circle cx={80} cy={50} r={SPIKE_BODY_RADIUS} fill={palette.front} />
    </G>
  );
}

/** 반짝임 (AI 보안): 큰 네 꼭짓점 별과 작은 별 하나, 점 하나 */
export function SparkleShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  return (
    <G>
      <Backdrop color={palette.back} />
      <Path d="M80 8 C84 36 90 44 118 50 C90 56 84 64 80 92 C76 64 70 56 42 50 C70 44 76 36 80 8 Z" fill={palette.front} />
      <Path d="M116 8 C117 17 119 19 128 20 C119 21 117 23 116 32 C115 23 113 21 104 20 C113 19 115 17 116 8 Z" fill={palette.mark} />
      <Circle cx={40} cy={78} r={4} fill={palette.mark} />
    </G>
  );
}

/** 낚시 바늘 (사이버 범죄): 위에서 내려온 줄 끝의 바늘과 미끼 */
export function HookShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  return (
    <G>
      <Backdrop color={palette.back} />
      <Path d="M96 0 V56 a22 22 0 0 1 -44 0 V44" fill="none" stroke={palette.front} strokeWidth={7} strokeLinecap="round" />
      <Rect x={43} y={33} width={18} height={12} rx={3} fill={palette.mark} />
      <Path d="M43 34 L52 40 L61 34" fill="none" stroke={palette.back} strokeWidth={2} />
    </G>
  );
}

/** 사람 (계정·인증): 머리와 어깨, 모서리의 확인 표시 */
export function AvatarShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  return (
    <G>
      <Backdrop color={palette.back} />
      <Circle cx={72} cy={36} r={16} fill={palette.front} />
      <Path d="M36 88 a36 30 0 0 1 72 0 Z" fill={palette.front} />
      <Circle cx={112} cy={32} r={12} fill={palette.mark} />
      <Path d="M106 32 l4.5 4.5 l8 -9" fill="none" stroke={palette.back} strokeWidth={3.5} strokeLinecap="round" />
    </G>
  );
}

// 암호 판: 겉 고리·안 고리 반지름, 눈금 개수와 위치 반지름 범위
const DIAL_OUTER_RADIUS = 40;
const DIAL_INNER_RADIUS = 20;
const DIAL_TICK_COUNT = 12;
const DIAL_TICK_START_RADIUS = 27;
const DIAL_TICK_END_RADIUS = 33;

/** 암호 판 (암호 기술): 눈금 낀 두 겹 고리와 맞춤 표시 */
export function DialShape({ palette }: { palette: SbCoverPalette }): ReactNode {
  const tickAngles = Array.from({ length: DIAL_TICK_COUNT }, (_, tickIndex) => (tickIndex * 2 * Math.PI) / DIAL_TICK_COUNT);
  return (
    <G>
      <Backdrop color={palette.back} />
      <Circle cx={80} cy={50} r={DIAL_OUTER_RADIUS} fill="none" stroke={palette.front} strokeWidth={7} />
      {tickAngles.map((angle) => (
        <Line
          key={angle}
          x1={80 + Math.cos(angle) * DIAL_TICK_START_RADIUS}
          y1={50 + Math.sin(angle) * DIAL_TICK_START_RADIUS}
          x2={80 + Math.cos(angle) * DIAL_TICK_END_RADIUS}
          y2={50 + Math.sin(angle) * DIAL_TICK_END_RADIUS}
          stroke={palette.front}
          strokeWidth={3}
          strokeLinecap="round"
        />
      ))}
      <Circle cx={80} cy={50} r={DIAL_INNER_RADIUS} fill="none" stroke={palette.front} strokeWidth={5} />
      <Circle cx={80} cy={50} r={6} fill={palette.mark} />
      <Rect x={75} y={6} width={10} height={14} rx={3} fill={palette.mark} />
    </G>
  );
}

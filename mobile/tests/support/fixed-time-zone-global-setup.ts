/**
 * 테스트 시간대 고정: 실행 컴퓨터 시간대와 무관하게 사용자 기준 시간대(Asia/Seoul)로 실행 (#264)
 * 로컬 Date 생성자·getHours 등을 쓰는 날짜 표기 테스트가 UTC·미국 서부 CI 에서 하루 밀리지 않게 함
 */
import { DEFAULT_TIME_ZONE } from '../../src/data/models/quiet-hours';

export default function fixTestTimeZone(): void {
  // globalSetup 에서 바꾼 환경 변수는 이후 뜨는 테스트 워커에 그대로 전달됨
  process.env.TZ = DEFAULT_TIME_ZONE;
}

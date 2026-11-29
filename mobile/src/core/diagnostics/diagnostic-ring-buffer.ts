/**
 * 상한 있는 링버퍼: 가득 차면 가장 오래된 것부터 버림 (앱 메모리 상한 고정)
 */
export class DiagnosticRingBuffer<T> {
  private readonly entries: T[] = [];

  constructor(readonly capacity: number) {}

  push(entry: T): void {
    this.entries.push(entry);
    if (this.entries.length > this.capacity) this.entries.splice(0, this.entries.length - this.capacity);
  }

  /** 오래된 것 > 최근 것 순서의 사본 */
  toArray(): T[] {
    return [...this.entries];
  }

  get size(): number {
    return this.entries.length;
  }

  clear(): void {
    this.entries.length = 0;
  }
}

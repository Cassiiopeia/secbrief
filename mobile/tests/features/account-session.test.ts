import type { SignedInAccount } from '@/data/models/account';

type AuthListener = (account: SignedInAccount | undefined) => void;

let emitSignedInAccount: AuthListener = () => undefined;

jest.mock('@/data/sources/firebase-auth-client', () => ({
  findIdToken: jest.fn(),
  isAccountSignInSupported: () => true,
  subscribeSignedInAccount: (listener: AuthListener) => {
    emitSignedInAccount = listener;
    return () => undefined;
  },
}));
jest.mock('@/data/sources/secbrief-api-client', () => ({ registerApiAuthTokenProvider: jest.fn() }));

import { readCanReadServerAccount, setIsServerSignInRunning, startAccountSession } from '@/features/account/account-session';

const SIGNED_IN_ACCOUNT = { provider: 'GOOGLE' } as unknown as SignedInAccount;

describe('서버 계정 값 조회 가능 여부 (#312)', () => {
  beforeAll(() => startAccountSession());

  test('로그인 전에는 불가', () => {
    expect(readCanReadServerAccount()).toBe(false);
  });

  test('로그인했어도 서버 가입 호출이 도는 동안은 불가, 끝나면 가능', () => {
    emitSignedInAccount(SIGNED_IN_ACCOUNT);
    setIsServerSignInRunning(true);
    expect(readCanReadServerAccount()).toBe(false);
    setIsServerSignInRunning(false);
    expect(readCanReadServerAccount()).toBe(true);
  });

  test('로그아웃하면 다시 불가', () => {
    emitSignedInAccount(undefined);
    expect(readCanReadServerAccount()).toBe(false);
  });
});

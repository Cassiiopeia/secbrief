/**
 * 카카오 로그인 순서: 서버 nonce 발급 > 같은 nonce 로 카카오 로그인 > 같은 nonce 로 토큰 교환
 */
import { requestKakaoCustomToken, requestKakaoNonce } from '@/data/sources/auth-provider-source';
import { postApiData } from '@/data/sources/secbrief-api-client';

jest.mock('@/data/sources/secbrief-api-client', () => ({ fetchApiData: jest.fn(), postApiData: jest.fn() }));

const postApiDataMock = jest.mocked(postApiData);

describe('카카오 로그인 서버 요청', () => {
  beforeEach(() => postApiDataMock.mockReset());

  it('nonce 를 서버에서 받는다', async () => {
    postApiDataMock.mockResolvedValue({ nonce: 'server-nonce', expiresInSeconds: 600 });

    await expect(requestKakaoNonce()).resolves.toBe('server-nonce');
    expect(postApiDataMock).toHaveBeenCalledWith('/api/v1/auth/kakao/nonce', {});
  });

  it('교환 요청에 받은 nonce 를 그대로 싣는다', async () => {
    postApiDataMock.mockResolvedValue({ customToken: 'custom-token' });

    await expect(requestKakaoCustomToken('id-token', 'server-nonce')).resolves.toBe('custom-token');
    expect(postApiDataMock).toHaveBeenCalledWith('/api/v1/auth/kakao/firebase-token', { idToken: 'id-token', rawNonce: 'server-nonce' });
  });

  it('nonce 없는 응답은 실패다', async () => {
    postApiDataMock.mockResolvedValue({});

    await expect(requestKakaoNonce()).rejects.toThrow();
  });
});

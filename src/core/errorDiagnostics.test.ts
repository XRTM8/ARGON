import { describe, expect, it } from 'vitest';
import { diagnoseDownloadError } from './errorDiagnostics';

describe('diagnoseDownloadError', () => {
  it('classifies auth/expired errors with refresh_url recovery', () => {
    const res = diagnoseDownloadError('HTTP 403 Forbidden - link expired', 'en');
    expect(res.code).toBe('auth_expired');
    expect(res.recovery).toBe('refresh_url');

    const ar = diagnoseDownloadError('401 Unauthorized', 'ar');
    expect(ar.code).toBe('auth_expired');
    expect(ar.recovery).toBe('refresh_url');
    expect(ar.actionLabel).toBeTruthy();
  });

  it('classifies 404 errors as not_found with refresh_url recovery', () => {
    const res = diagnoseDownloadError('Server returned 404 Not Found', 'en');
    expect(res.code).toBe('not_found');
    expect(res.recovery).toBe('refresh_url');
  });

  it('classifies 429 rate limiting with retry recovery', () => {
    expect(diagnoseDownloadError('HTTP 429 Too Many Requests', 'en')).toMatchObject({
      code: 'rate_limited',
      recovery: 'retry'
    });
  });

  it('classifies disk full and permission errors with storage recovery', () => {
    expect(diagnoseDownloadError('write failed: ENOSPC no space left', 'en')).toMatchObject({
      code: 'disk_full',
      recovery: 'storage'
    });
    expect(diagnoseDownloadError('EACCES: permission denied', 'en')).toMatchObject({
      code: 'permission_denied',
      recovery: 'storage'
    });
  });

  it('classifies TLS, range, and network errors accurately', () => {
    expect(diagnoseDownloadError('TLS handshake certificate error', 'en')).toMatchObject({
      code: 'tls_error',
      recovery: 'retry'
    });
    expect(diagnoseDownloadError('Server sent invalid Content-Range header', 'en')).toMatchObject({
      code: 'range_error',
      recovery: 'retry'
    });
    expect(diagnoseDownloadError('ECONNRESET connection reset by peer', 'en')).toMatchObject({
      code: 'network_error',
      recovery: 'retry'
    });
    expect(diagnoseDownloadError('DNS lookup failed (ENOTFOUND)', 'en')).toMatchObject({
      code: 'network_error',
      recovery: 'retry'
    });
  });

  it('preserves raw detail for unknown errors and handles empty input', () => {
    const unknown = diagnoseDownloadError('Unexpected checksum anomaly', 'en');
    expect(unknown.code).toBe('unknown');
    expect(unknown.detail).toBe('Unexpected checksum anomaly');
    expect(unknown.recovery).toBe('retry');

    expect(diagnoseDownloadError('', 'en')).toMatchObject({
      code: 'unknown',
      recovery: 'none'
    });
  });
});

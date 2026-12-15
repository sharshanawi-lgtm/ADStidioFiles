import { createHash, createHmac, randomBytes } from 'node:crypto';
import { getSql } from './db';

export const SESSION_DURATION_SECONDS = 3600;
const WINDOW_MINUTES = 15;

function hashToken(token: string): string {
  return createHash('sha256').update(token).digest('hex');
}

function rateBucket(kind: string, value: string): string {
  const pepper = process.env.RATE_LIMIT_PEPPER;
  if (!pepper || pepper.length < 32) throw new Error('RATE_LIMIT_PEPPER must be configured');
  return createHmac('sha256', pepper).update(kind + ':' + value).digest('hex');
}

export async function isRateLimited(request: Request, email: string, purpose: 'login' | 'register' = 'login'): Promise<boolean> {
  // Vercel overwrites X-Forwarded-For to avoid client-supplied IP spoofing.
  const ip = (request.headers.get('x-forwarded-for') || 'local').split(',')[0].trim().slice(0, 64);
  const sql = getSql();
  for (const [kind, value, limit] of [
    ['ip', ip, 30],
    ['ip-email', ip + ':' + email, 8],
  ] as const) {
    const bucket = rateBucket(purpose + ':' + kind, value);
    const rows = await sql`
      INSERT INTO public.auth_rate_limits (bucket_hash, attempts, window_started_at)
      VALUES (${bucket}, 1, NOW())
      ON CONFLICT (bucket_hash) DO UPDATE
      SET attempts = CASE
        WHEN auth_rate_limits.window_started_at < NOW() - INTERVAL '15 minutes' THEN 1
        ELSE auth_rate_limits.attempts + 1
      END,
      window_started_at = CASE
        WHEN auth_rate_limits.window_started_at < NOW() - INTERVAL '15 minutes' THEN NOW()
        ELSE auth_rate_limits.window_started_at
      END
      RETURNING attempts
    `;
    if (Number(rows[0]?.attempts ?? 0) > limit) return true;
  }
  return false;
}

export async function issueSession(userId: string): Promise<string> {
  const token = randomBytes(32).toString('base64url');
  const tokenHash = hashToken(token);
  const sql = getSql();
  await sql`
    INSERT INTO public.auth_sessions (token_hash, user_id, expires_at)
    VALUES (${tokenHash}, ${userId}::bigint, NOW() + INTERVAL '1 hour')
  `;
  return token;
}

function bearerToken(request: Request): string | null {
  const header = request.headers.get('authorization') || '';
  const match = /^Bearer ([a-zA-Z0-9_-]{43})$/.exec(header);
  return match ? match[1] : null;
}

export async function authorizedUser(request: Request) {
  const token = bearerToken(request);
  if (!token) return null;
  const sql = getSql();
  const rows = await sql`
    SELECT u.id::text AS id, u.name, u.email
    FROM public.auth_sessions AS s
    JOIN public.users AS u ON u.id = s.user_id
    WHERE s.token_hash = ${hashToken(token)}
      AND s.expires_at > NOW()
    LIMIT 1
  `;
  return rows[0] ? {id: String(rows[0].id), name: String(rows[0].name), email: String(rows[0].email)} : null;
}

export async function revokeSession(request: Request): Promise<boolean> {
  const token = bearerToken(request);
  if (!token) return false;
  const sql = getSql();
  const result = await sql`
    DELETE FROM public.auth_sessions WHERE token_hash = ${hashToken(token)}
    RETURNING token_hash
  `;
  return result.length > 0;
}

import { NextResponse } from 'next/server';
import bcrypt from 'bcryptjs';
import { getSql } from '../../../lib/db';
import { isRateLimited, issueSession, SESSION_DURATION_SECONDS } from '../../../lib/auth';

export const runtime = 'nodejs';
export const dynamic = 'force-dynamic';

const headers = { 'Cache-Control': 'no-store', 'Pragma': 'no-cache' };
const response = (body: object, status = 200) => NextResponse.json(body, {status, headers});
let fakeHash: Promise<string> | undefined;

async function limitedJson(request: Request): Promise<unknown> {
  if (!(request.headers.get('content-type') || '').toLowerCase().startsWith('application/json')) throw new Error('BAD_CONTENT_TYPE');
  if (Number(request.headers.get('content-length') || 0) > 4096) throw new Error('BODY_TOO_LARGE');
  const reader = request.body?.getReader();
  if (!reader) throw new Error('BAD_BODY');
  const parts: Uint8Array[] = [];
  let length = 0;
  while (true) {
    const {done, value} = await reader.read();
    if (done) break;
    length += value.byteLength;
    if (length > 4096) { await reader.cancel(); throw new Error('BODY_TOO_LARGE'); }
    parts.push(value);
  }
  const all = new Uint8Array(length);
  let offset = 0;
  for (const part of parts) {all.set(part,offset);offset += part.length;}
  return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(all));
}

export async function POST(request: Request) {
  let body: unknown;
  try { body = await limitedJson(request); }
  catch (e) {
    if (e instanceof Error && e.message === 'BODY_TOO_LARGE') return response({success:false,message:'Request too large'}, 413);
    if (e instanceof Error && e.message === 'BAD_CONTENT_TYPE') return response({success:false,message:'Content type must be JSON'}, 415);
    return response({success:false,message:'Invalid JSON'}, 400);
  }
  if (!body || typeof body !== 'object' || Array.isArray(body)) return response({success:false,message:'Invalid credentials'}, 400);
  const {email,password} = body as Record<string,unknown>;
  if (typeof email !== 'string' || typeof password !== 'string' ||
      email.length > 254 || password.length > 72 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email.trim()) ||
      password.length === 0) return response({success:false,message:'Invalid credentials'},400);
  const normalizedEmail = email.trim().toLowerCase();
  try {
    if (await isRateLimited(request, normalizedEmail)) {
      return response({success:false,message:'Too many login attempts. Try again later.'},429);
    }
    const sql = getSql();
    const rows = await sql`
      SELECT id::text, name, email, password_hash
      FROM public.users WHERE email = ${normalizedEmail} LIMIT 1
    `;
    const user = rows[0];
    const dummyHash = fakeHash ??= bcrypt.hash('not-an-actual-user', 12);
    const verified = await bcrypt.compare(password, String(user?.password_hash || await dummyHash));
    if (!user || !verified) return response({success:false,message:'Invalid email or password'},401);
    const token = await issueSession(String(user.id));
    return response({
      success:true,
      message:'Login successful',
      token,
      expiresIn:SESSION_DURATION_SECONDS,
      user:{id:String(user.id),name:String(user.name),email:String(user.email)}
    });
  } catch {
    return response({success:false,message:'Unable to process login'},500);
  }
}

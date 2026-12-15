import { NextResponse } from 'next/server';
import bcrypt from 'bcryptjs';
import { getSql } from '../../../lib/db';
import { isRateLimited } from '../../../lib/auth';

export const runtime = 'nodejs';
export const dynamic = 'force-dynamic';

const headers = { 'Cache-Control': 'no-store', 'Pragma': 'no-cache' };
const send = (body: object, status: number) => NextResponse.json(body, {status, headers});

async function readLimitedJson(request: Request): Promise<unknown> {
  if (!(request.headers.get('content-type') || '').toLowerCase().startsWith('application/json')) throw new Error('CONTENT_TYPE');
  if (Number(request.headers.get('content-length') || '0') > 4096) throw new Error('TOO_LARGE');
  const reader = request.body?.getReader();
  if (!reader) throw new Error('BAD_REQUEST');
  const parts: Uint8Array[] = [];
  let count = 0;
  while (true) {
    const {done,value} = await reader.read();
    if (done) break;
    count += value.byteLength;
    if (count > 4096) { await reader.cancel(); throw new Error('TOO_LARGE'); }
    parts.push(value);
  }
  const combined = new Uint8Array(count);
  let offset = 0;
  for (const part of parts) { combined.set(part,offset); offset+=part.byteLength; }
  return JSON.parse(new TextDecoder('utf-8',{fatal:true}).decode(combined));
}

export async function POST(request: Request) {
  let body: unknown;
  try {
    body = await readLimitedJson(request);
  } catch (e) {
    if (e instanceof Error && e.message === 'CONTENT_TYPE') return send({success:false,message:'Use application/json'},415);
    if (e instanceof Error && e.message === 'TOO_LARGE') return send({success:false,message:'Request too large'},413);
    return send({success:false,message:'Invalid JSON'},400);
  }
  if (!body || typeof body !== 'object' || Array.isArray(body)) return send({success:false,message:'Invalid registration details'},400);
  const {name,email,password} = body as Record<string,unknown>;
  if (typeof name !== 'string' || typeof email !== 'string' || typeof password !== 'string') {
    return send({success:false,message:'Name, email and password are required'},400);
  }
  const normalizedName=name.trim().replace(/\s+/g,' ');
  const normalizedEmail=email.trim().toLowerCase();
  if (normalizedName.length < 2 || normalizedName.length > 100 ||
      normalizedEmail.length > 254 || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(normalizedEmail) ||
      password.length < 12 || password.length > 72) {
    return send({success:false,message:'Enter a 2-100 character name, valid email, and password of 12-72 characters'},400);
  }
  try {
    if (await isRateLimited(request,normalizedEmail,'register')) {
      return send({success:false,message:'Too many attempts. Try again in 15 minutes.'},429);
    }
    const passwordHash = await bcrypt.hash(password,12);
    const sql = getSql();
    const rows = await sql`
      INSERT INTO public.users (name,email,password_hash)
      VALUES (${normalizedName},${normalizedEmail},${passwordHash})
      ON CONFLICT DO NOTHING
      RETURNING id::text
    `;
    if (rows.length === 0) return send({success:false,message:'That email address is already registered'},409);
    return send({success:true,message:'Account created. Please sign in.'},201);
  } catch {
    return send({success:false,message:'Unable to create account right now'},500);
  }
}

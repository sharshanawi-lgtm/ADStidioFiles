import { NextResponse } from 'next/server';
import bcrypt from 'bcryptjs';
import { getSql } from '../../../lib/db';

export const runtime = 'nodejs';
export const dynamic = 'force-dynamic';

export async function POST(request: Request) {
  try {
    const body: unknown = await request.json().catch(() => null);
    if (typeof body !== 'object' || body === null || Array.isArray(body)) {
      return NextResponse.json({success:false,message:'A JSON object is required'}, {status:400,headers:{'Cache-Control':'no-store'}});
    }
    const { email, password } = body as Record<string,unknown>;
    if (typeof email !== 'string' || typeof password !== 'string' || !email.trim() || !password || email.length > 254 || password.length > 1024) {
      return NextResponse.json({success:false,message:'Valid email and password are required'}, {status:400,headers:{'Cache-Control':'no-store'}});
    }
    const normalizedEmail = email.trim().toLowerCase();
    const sql = getSql();
    const rows = await sql`SELECT id::text, name, email, password_hash FROM public.users WHERE email = ${normalizedEmail} LIMIT 1`;
    const user = rows[0];
    const valid = user ? await bcrypt.compare(password, String(user.password_hash)) : false;
    if (!valid) {
      return NextResponse.json({success:false,message:'Invalid email or password'}, {status:401,headers:{'Cache-Control':'no-store'}});
    }
    return NextResponse.json({
      success:true,
      message:'Login successful',
      user:{id:user.id,name:user.name,email:user.email}
    },{headers:{'Cache-Control':'no-store'}});
  } catch {
    return NextResponse.json({success:false,message:'Unable to process login'}, {status:500,headers:{'Cache-Control':'no-store'}});
  }
}

import { NextResponse } from 'next/server';
import { revokeSession } from '../../../lib/auth';

export const runtime = 'nodejs';
export const dynamic = 'force-dynamic';

export async function POST(request: Request) {
  try {
    const revoked = await revokeSession(request);
    return NextResponse.json({success:revoked,message:revoked?'Logged out':'Unauthorized'},{status:revoked?200:401,headers:{'Cache-Control':'no-store'}});
  } catch {
    return NextResponse.json({success:false,message:'Unable to log out'},{status:500,headers:{'Cache-Control':'no-store'}});
  }
}

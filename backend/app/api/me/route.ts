import { NextResponse } from 'next/server';
import { authorizedUser } from '../../../lib/auth';

export const runtime = 'nodejs';
export const dynamic = 'force-dynamic';

export async function GET(request: Request) {
  try {
    const user = await authorizedUser(request);
    if (!user) return NextResponse.json({success:false,message:'Unauthorized'},{status:401,headers:{'Cache-Control':'no-store'}});
    return NextResponse.json({success:true,user},{headers:{'Cache-Control':'no-store'}});
  } catch {
    return NextResponse.json({success:false,message:'Unable to verify session'},{status:500,headers:{'Cache-Control':'no-store'}});
  }
}

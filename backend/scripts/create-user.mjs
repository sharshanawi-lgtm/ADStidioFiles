import { neon } from '@neondatabase/serverless';
import bcrypt from 'bcryptjs';
import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';
const sql = neon(process.env.DATABASE_URL || '');
const rl = createInterface({input:stdin,output:stdout});
try {
  const name = (await rl.question('Name: ')).trim();
  const email = (await rl.question('Email: ')).trim().toLowerCase();
  const password = await rl.question('New test password (visible while typing, use a unique password): ');
  if (!name || !/^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email) || password.length < 12) throw Error('Name, valid email, and password of at least 12 characters required');
  const passwordHash = await bcrypt.hash(password, 12);
  await sql`INSERT INTO public.users (name,email,password_hash) VALUES (${name},${email},${passwordHash})`;
  console.log('User created');
} catch (error) {
  console.error(error instanceof Error ? error.message : 'Failed');
  process.exitCode = 1;
} finally {rl.close()}

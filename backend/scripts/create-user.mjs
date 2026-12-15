import { neon } from '@neondatabase/serverless';
import bcrypt from 'bcryptjs';
import { createInterface } from 'node:readline/promises';
import { stdin, stdout } from 'node:process';
import { Writable } from 'node:stream';

const sql = neon(process.env.DATABASE_URL || '');
let hideInput = false;
const terminalOutput = new Writable({
  write(chunk, _encoding, callback) {
    if (!hideInput) stdout.write(chunk);
    callback();
  },
});
const rl = createInterface({input:stdin, output:terminalOutput, terminal:true});
try {
  const name = (await rl.question('Name: ')).trim();
  const email = (await rl.question('Email: ')).trim().toLowerCase();
  hideInput = true;
  const password = await rl.question('New password (not shown): ');
  hideInput = false;
  stdout.write('\n');
  if (!name || name.length > 100 || !/^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$/.test(email) ||
      email.length > 254 || password.length < 12 || password.length > 72) {
    throw Error('Name, valid email and a password of 12-72 characters are required');
  }
  const hash = await bcrypt.hash(password,12);
  await sql`INSERT INTO public.users (name,email,password_hash) VALUES (${name},${email},${hash})`;
  console.log('User created');
} catch (e) {
  hideInput = false;
  console.error(e instanceof Error ? e.message : 'Unable to create user');
  process.exitCode = 1;
} finally { rl.close(); }

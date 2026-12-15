import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
test('login endpoint validates credentials and avoids returning hashes',()=>{
  const source = readFileSync(new URL('../app/api/login/route.ts', import.meta.url),'utf8');
  assert.match(source, /bcrypt\.compare/);
  assert.match(source, /status:401/);
  assert.match(source, /password_hash/);
  assert.doesNotMatch(source, /user:\{[^}]*password_hash/);
});
test('schema stores hashed password',()=>{
  const schema=readFileSync(new URL('../sql/schema.sql',import.meta.url),'utf8');
  assert.match(schema,/password_hash TEXT NOT NULL/);
});

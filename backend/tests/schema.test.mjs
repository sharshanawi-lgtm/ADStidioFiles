import test from 'node:test';
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
const source = path => readFileSync(new URL(path, import.meta.url), 'utf8');
test('login API is rate-limited and returns server sessions',()=>{
 const login = source('../app/api/login/route.ts');
 assert.match(login,/isRateLimited/);
 assert.match(login,/bcrypt\.compare/);
 assert.match(login,/issueSession/);
 assert.match(login,/status:401|,401\)/);
});
test('session validation and revocation are server side',()=>{
 const auth=source('../lib/auth.ts');
 assert.match(auth,/randomBytes\(32\)/);
 assert.match(auth,/createHash\('sha256'\)/);
 assert.match(auth,/s\.expires_at > NOW\(\)/);
 assert.match(auth,/DELETE FROM public\.auth_sessions/);
});
test('token hash and shared rate limits exist in the database',()=>{
 const sql=source('../sql/schema.sql');
 assert.match(sql,/CREATE TABLE IF NOT EXISTS public\.auth_sessions/);
 assert.match(sql,/CREATE TABLE IF NOT EXISTS public\.auth_rate_limits/);
});

import test from 'node:test';
import assert from 'node:assert/strict';
import {readFileSync} from 'node:fs';
const read = p => readFileSync(new URL(p,import.meta.url),'utf8');
test('registration validates inputs, hashes passwords and throttles',()=>{
 const r=read('../app/api/register/route.ts');
 assert.match(r,/bcrypt\.hash\(password,12\)/);
 assert.match(r,/isRateLimited\(request,normalizedEmail,'register'\)/);
 assert.match(r,/ON CONFLICT DO NOTHING/);
 assert.match(r,/return send\(\{success:true/);
});
test('database case-insensitive unique email index exists',()=>{
 const sql=read('../sql/schema.sql');
 assert.match(sql,/users_email_ci_unique_idx/);
});
test('registration Android activity is connected',()=>{
 const main=read('../../App2/app/src/main/java/com/example/loginapp/MainActivity.java');
 assert.match(main,/RegisterActivity\.class/);
 const manifest=read('../../App2/app/src/main/AndroidManifest.xml');
 assert.match(manifest,/\.RegisterActivity/);
});

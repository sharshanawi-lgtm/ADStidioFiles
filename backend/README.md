# Android Login Backend

This is a Next.js REST API for the existing Android Java app in `App2/`. Deploy it separately on Vercel with **Root Directory = `backend`**.

## Configuration
1. Create a Neon PostgreSQL database and run `sql/schema.sql`.
2. Set `DATABASE_URL` in Vercel (production) and in a **local** `.env.local` file. Never commit actual credentials.
3. From `backend/`, run `npm install` and `npm run dev`.
4. To create a test user locally: `node --env-file=.env.local scripts/create-user.mjs` (Node 20+). This simple script echoes the password, so use a **unique demo password**. Do not use it for production account creation.
5. Test: `GET /api/health` returns `{"status":"ok",...}`; `POST /api/login` accepts `{"email":"...","password":"..."}` and returns `success: true` for valid credentials. Failed credentials return HTTP 401 and `success: false`.

## Android
Change `API_URL` in `App2/app/src/main/java/com/example/loginapp/MainActivity.java` to the public Vercel production domain + `/api/login`. Deployment-specific preview URLs often have Vercel Authentication and cannot be used by an ordinary Android client.

## Security / scope
The API **verifies credentials only**, and does **not** establish an authenticated session or issue an access token. Do not treat `success: true` or showing HomeActivity as authorization for protected data. Before production use add proper session/token handling, server-side authorization, rate limiting, secure signup/password reset, and audit logging. Do not put database credentials or Vercel bypass secrets in the APK.

# Android Login API

Vercel project: `android-login-backend`. Source files live in `backend/` of the `ADStidioFiles` repository. The current Vercel deployment was created from source files; **the GitHub repository is not linked for automatic deployment**.

## Setup
1. Neon project `AndroidLoginApp`: run `sql/schema.sql`.
2. Configure `DATABASE_URL` and a private, random `RATE_LIMIT_PEPPER` (at least 32 chars) in Vercel. Locally, put them in `.env.local` (ignored by Git).
3. `npm install && npm run dev` in the `backend` directory.
4. Create a demo user using `node --env-file=.env.local scripts/create-user.mjs` (Node 20+); use a *unique* demo password; the interactive script masks input. No public registration API exists.

## API endpoints
- `GET /api/health` — health only.
- `POST /api/login` — JSON `{"email":"...","password":"..."}`. Success includes `token` and `expiresIn:3600`.
- `GET /api/me` — `Authorization: Bearer <token>`; obtains current user from server-side session table.
- `POST /api/logout` — `Authorization: Bearer <token>`; removes server-side session.

Sessions are opaque 256-bit random bearer tokens. Only SHA-256 hashes are persisted in Postgres. Sessions expire in one hour and can be revoked. Throttling is shared across instances, enforced in Postgres, with 15-minute per-IP and per-IP-email windows. A public mobile API is still exposed; add Vercel WAF / bot-abuse monitoring for real-world use.

The Android Java app does not persist the token on disk. It keeps it in the same-app activity Intent and checks `/api/me` before showing account data. If the process or task is lost, sign in again. Treat the Intent token as sensitive, do not log or export it.

## Security notes
- Never commit `.env.local`, DB credentials, Vercel bypass secrets, real passwords, or bearer tokens.
- Use HTTPS and your public **production alias** `https://android-login-backend.vercel.app`, not the protected preview URL.
- Don't add login data to Android logs or analytics.
- Sessions don't survive client reinstalls and expire after one hour; no refresh tokens.
- No signup, recovery, email verification, MFA, device attestation, or security monitoring is configured. These are needed before offering the app to untrusted public users.
- Database role currently uses the Neon project owner; use a restricted runtime role for production hardening.
- Run `npm audit` and Android dependency checks regularly; pin dependencies via a reviewed lockfile and test releases on device.

## Create account from Android
The Android app includes `RegisterActivity`, linked from the login screen. It submits `name`, `email`, and `password` to `POST /api/register`. The backend validates inputs, throttles attempts, hashes passwords with bcrypt (cost 12), prevents duplicate emails, and stores the record in `public.users`. Success returns HTTP 201, then the Android UI returns to sign in; it does not automatically authorize or log in the new user.

**Important:** This is a basic demo-registration flow, **without email-address ownership verification**. Anyone who can reach the public endpoint may create an account using an email address they enter. For production, add verified-email enrollment, abuse controls and account recovery before relying on email identity.

# ONE Wallet

ONE Wallet is an Android wallet application built with Kotlin and Jetpack Compose. It includes fiat and crypto views, manual deposits and withdrawals, peer-to-peer transfers, QR payment utilities, notifications, referrals, administration, and Tranzak checkout.

The Android interface is primarily French and Haitian Creole, with `FR`, `HT`, and `EN` language support.

## Backend

The target backend is Supabase:

- Supabase Auth for Google sign-in.
- Postgres with row-level security for wallet and transaction data.
- Authenticated SQL RPCs for financial writes; the Android app does not directly write balances or ledger rows.
- Supabase Edge Functions for Tranzak verification/webhooks and account deletion.

No Firebase users or records are imported. Existing users must create fresh Supabase accounts.

The original 21-table schema in `supabase/migrations/20261205000000_wallet_backend.sql` has already been applied to the configured project. Apply the remaining migrations in timestamp order before using the backend:

1. `20261205010000_tranzak_atomic_credit.sql`
2. `20261205120000_one_wallet_financial_rpcs.sql`
3. `20261205130000_wallet_auxiliary_rpcs.sql`
4. `20261205140000_secure_account_deletion.sql`
5. `20261205150000_private_recipient_search.sql`
6. `20261205160000_wallet_read_rpcs.sql`
7. `20261205170000_wallet_recipient_id_rpc.sql`

These are additive backend changes; they do not import historical data. Do not rerun the initial table migration against the existing project.

Crypto sends are disabled in the Android app until a trusted chain worker and server-side authorization are configured. The database RPC can record pending requests, but they must not be presented as on-chain transfers or enabled before that worker exists. Fiat transfers require server-verified PIN confirmation; biometric-only confirmation is not accepted.

## Requirements

- Windows 10 or 11
- Android Studio with Android SDK 36
- JDK 17 or newer
- Android device or emulator with API 24 or newer
- Node.js 22 for local Edge Function tests
- Supabase CLI for CLI-based deployment (optional if using the Supabase Dashboard)

## Installation: from clone to APK

These steps take a fresh machine from cloning the repository to an installable APK. Commands are for Windows PowerShell; macOS/Linux equivalents are noted where they differ.

### 1. Install the prerequisites

- [Git](https://git-scm.com/downloads)
- [Android Studio](https://developer.android.com/studio). On first launch, let it install the **Android SDK Platform 36** and **Android SDK Build-Tools**. It also installs a JDK 17+ and creates the debug keystore used in step 5.
- JDK 17 or newer on your `PATH` (check with `java -version`). You can use the JDK bundled with Android Studio: `C:\Program Files\Android\Android Studio\jbr\bin`.
- Node.js 22+ (only to run the Edge Function tests).

### 2. Clone the repository

```powershell
git clone https://github.com/jonisondednette02-ui/Mr.git
cd Mr
```

### 3. Point Gradle to the Android SDK

Create a `local.properties` file at the project root (it is git-ignored). Android Studio creates it automatically when you open the project; otherwise:

```powershell
"sdk.dir=$($env:LOCALAPPDATA -replace '\\','/')/Android/Sdk" | Out-File -Encoding ascii local.properties
```

On macOS/Linux: `echo "sdk.dir=$HOME/Library/Android/sdk" > local.properties` (macOS) or `echo "sdk.dir=$HOME/Android/Sdk" > local.properties` (Linux).

### 4. Create the `.env` file

```powershell
Copy-Item .env.example .env
```

Open `.env` and fill in the client values (see [Android setup](#android-setup)): `SUPABASE_URL`, `SUPABASE_ANON_KEY`, `SUPABASE_TRANZAK_FUNCTION_URL`, `GOOGLE_WEB_CLIENT_ID` and `ALCHEMY_API_KEY`. Never commit `.env`, and never put a Supabase service-role key or a Tranzak key in it for the app.

### 5. Add the debug keystore

The debug build is signed with `debug.keystore` at the project root (git-ignored). Copy the one Android Studio created:

```powershell
Copy-Item "$env:USERPROFILE\.android\debug.keystore" .\debug.keystore
```

If it does not exist yet, generate one:

```powershell
keytool -genkeypair -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US"
```

For Google sign-in, register this keystore's SHA-1 (`keytool -list -v -keystore debug.keystore -storepass android`) on the Android OAuth client in Google Cloud.

### 6. Build the APK

```powershell
java -classpath .\gradle\wrapper\gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain assembleDebug
```

On macOS/Linux: `./gradlew assembleDebug`. The first build downloads Gradle and the dependencies, which takes several minutes.

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

### 7. Install it on a phone

Enable **Developer options → USB debugging** on the phone, connect it, then:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" install -r .\app\build\outputs\apk\debug\app-debug.apk
```

You can also copy the APK to the phone and open it (allow installs from unknown sources).

### 8. Backend (one time per Supabase project)

The app needs the Supabase backend configured once: apply the [database migrations](#apply-database-migrations), [deploy the Edge Functions](#deploy-edge-functions) and set their secrets. Skip this when using the existing configured project.

## Android setup

1. Create a local environment file from the template:

   ```powershell
   Copy-Item .env.example .env
   ```

2. Set these public/client configuration values in `.env`:

   - `SUPABASE_URL`
   - `SUPABASE_ANON_KEY` (the Supabase publishable/anon key; never use a service-role key)
   - `SUPABASE_TRANZAK_FUNCTION_URL`
   - `GOOGLE_WEB_CLIENT_ID`

   `.env` is local-only and must not be committed. The checked-in `.env.example` contains placeholders.

3. Enable Google as an Auth provider in Supabase Dashboard and configure the Google OAuth client IDs/secrets there. Use the same Web client ID for `GOOGLE_WEB_CLIENT_ID`.

The Android app does not require `google-services.json`. It exchanges Google ID tokens with Supabase Auth and stores its Supabase session encrypted with Android Keystore.

## Apply database migrations

Use the Supabase Dashboard SQL Editor to apply migrations 1-7 from the list above in order. Review each SQL file before execution. The initial schema was applied manually and may not be recorded in the CLI migration history, so do not run `supabase db push` until that history is reconciled. The account-deletion migration configures user-scoped cascades and anonymizes counterpart transaction details; deletion is blocked while deposits, withdrawals, Tranzak payments, or crypto sends are pending.

## Deploy Edge Functions

Link the Supabase CLI to project `khsqxfzdziixwjhuugfx` if using the CLI, then deploy:

```powershell
supabase functions deploy tranzak --no-verify-jwt
supabase functions deploy delete-account
```

`tranzak` disables gateway JWT verification so it can receive provider webhooks; the function verifies Supabase user tokens for user routes and verifies webhook HMAC signatures itself. `delete-account` requires a Supabase-authenticated user and recent sign-in.

Configure `TRANZAK_API_KEY` and `TRANZAK_WEBHOOK_SECRET` as Supabase Edge Function secrets in the Dashboard. A test key (`tk_test_...`) works on its own. A live key (`tk_live_...`) moves real money and is refused unless the secret `TRANZAK_ALLOW_LIVE=true` is also set; use the live webhook secret with it. Never put either secret in Android, `.env`, source control, logs, or chat. Supabase supplies the function's project URL and service-role environment to Edge Functions; the service-role key must never be added to the Android app.

Configure the Tranzak webhook callback to:

```text
https://khsqxfzdziixwjhuugfx.supabase.co/functions/v1/tranzak/api/tranzak/webhook
```

## Tranzak payment safety

- The Android app calls the `tranzak` Supabase Edge Function.
- The server re-fetches/verifies payments with Tranzak and checks transaction ID, amount, currency, and reference before crediting.
- The server confirms a payment only through the atomic, idempotent `confirm_tranzak_payment_once` RPC.
- Webhooks are checked with HMAC-SHA256 over the exact raw request body.
- Browser redirects never confirm or credit a payment.

## Tests and build

Run the local Edge Function tests:

```powershell
node --test .\supabase\functions\tranzak\index.test.js .\supabase\functions\delete-account\index.test.js
```

These tests use mocked Supabase/Tranzak services. Live sandbox scenarios require the test secrets in Supabase and an authenticated test account; they must be run against the deployed sandbox integration before calling the migration complete.

Build the Android app on Windows with the checked-in wrapper JAR:

```powershell
java -classpath .\gradle\wrapper\gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain assembleDebug
```

Run JVM tests with:

```powershell
java -classpath .\gradle\wrapper\gradle-wrapper.jar org.gradle.wrapper.GradleWrapperMain testDebugUnitTest
```

## Cutover checklist

- Apply the seven remaining SQL migrations.
- Deploy both Supabase Edge Functions.
- Configure Google Auth in Supabase and local Android environment values.
- Set Tranzak test secrets privately in Supabase.
- Run the live sandbox scenarios, then verify payment credits and duplicate webhook handling.
- Keep crypto sends disabled until a trusted chain worker and server-side authorization are deployed.


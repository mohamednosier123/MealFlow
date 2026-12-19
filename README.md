# MealFlow Android (Kotlin, Jetpack Compose, Material 3)

Package-by-feature in one Gradle module (see "Architecture notes"). English (LTR) and Arabic (RTL), light and dark themes.

## Run
1. Start the backend with demo data: `docker compose down -v` once (to reset an old database), then run the backend with `SPRING_PROFILES_ACTIVE=dev`.
2. Open this folder in Android Studio, sync, run on an emulator (it talks to `http://10.0.2.2:8080/`; for a real phone change `API_BASE_URL` in `app/build.gradle.kts` and add the host to `res/xml/network_security_config.xml`).

## Demo accounts (dev profile, password `ChangeMe-123!`)
| Account | What you get |
|---|---|
| employee@demo.local | Order food, cart with exact subsidy breakdown, order tracking, wallet and transactions |
| vendor@demo.local | The above plus Manage: incoming orders (accept, prepare, ready, delivered) and menus |
| admin@demo.local | Everything: employees, departments, subsidy policies, company allowance, vendors and menus, orders |
| root@mealflow.local | Platform administrator: Create company. Has no employee profile, so there is no wallet or ordering |

## Ordering together
Menu → **Order together** → name it → share the code (Share button) → colleagues open Orders → **Join with code** (or you invite them by name) → everyone picks their items →
anyone confirms. The vendor sees one merged list; each person sees their own items and exactly what they pay (items + share of delivery - company contribution).
Items can still be added until the kitchen marks the order ready.

## Testing from a phone
Sign-in screen > **Server address** to point the app at your backend without rebuilding (see ../docs/DEPLOY_AND_TEST.md: laptop + free tunnel, or free hosting, or the APK built by GitHub Actions).

## Voice
The microphone button listens inside the app (it asks for microphone permission), shows what it hears, and tries Arabic then English (or the reverse); the language button next to it fixes one language.
On an emulator enable *Extended controls > Microphone > Virtual microphone uses host audio input*; a real phone is best.

## Notifications and push
In-app notifications work immediately (bell on Home). For phone alerts add Firebase: put your `google-services.json` in `app/` (see ../DEVELOPMENT_STATUS.md). The app builds and runs without it.

## Assistant
The **Assistant** tab understands Arabic (including Egyptian), English and mixes, by typing or the microphone. Try: `عايز ٢ فول و ٣ طعميه من بشندي`, `بكام الفول`, `المطاعم`, `عايز حاجة تحت ٥٠ جنيه`,
and to teach it: `اوردر كل مره من بشندي ١ فول ١ طعميه` then `اطلب المعتاد`. It prepares an order card with the exact price; only the Place order button sends it.

## Screens
Sign in; Home (greeting, wallet summary, allowance bars, recent orders); Restaurants (search, type filter); Menu (add/remove, availability);
Cart (server-computed quote: items + delivery - company contribution = you pay, with the policy notes; idempotent Place order); Orders (list, live status, cancel while SUBMITTED);
Order detail (timeline); Wallet (summary and paged transactions); Profile (roles, language switch); Manage (role-based admin screens).

## Architecture notes
- The app never computes money. It sends item ids and quantities; prices, subsidy and totals come from the backend.
- `LoadViewModel` gives every screen loading, success and error (with retry) states. `Actions` shows failures as readable messages.
- Manual dependency container (`AppContainer`) instead of Hilt, and one module instead of feature modules, so the project builds with the fewest moving parts first.
  Splitting into `core:*` / `feature:*` modules, Hilt, Room caching, FCM push, deep links, refresh tokens and tests are still to do (see ../DEVELOPMENT_STATUS.md).

## Not verified yet
This code was written without access to Gradle or Google's Maven repository, so it has never been compiled. Expect a few compile errors on the first build; send them to me.

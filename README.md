# Magic Buckets for Karoo

Two full-width, one-row Karoo data fields for Xert Magic Buckets: **Magic Buckets** (below) and **XMB Guidance** (what to ride now: interval or recovery, target watts, timer, interval count, challenge level).

A Hammerhead Karoo extension that shows Xert Magic Buckets as one full-width, one-row data field:
three tiles (Low / High / Peak, in Xert blue / yellow / red). Each tile shows today's remaining
target on top and what this ride has filled below. The colour rises from the bottom as the
bucket fills, and a check mark replaces the label when it's full.

![field mockup](docs/field-mockup.png)

![guidance mockup](docs/xmb-guidance-concept.png)

## Status (v0.1)

| Part | State |
|---|---|
| Karoo extension + data field | Done |
| Live power at 1 Hz while recording | Done |
| Sign in with Xert on the Karoo (OAuth PKCE) | Done; partner app approved (`magic_buckets_for_karoo_lpswpl`), untested on device |
| Today's remaining targets + signature from Xert | Done, untested against Xert |
| Type targets in by hand | Done |
| Demo mode (fake power, to try it indoors) | Done |
| Bucket maths | **Stand-in** (rough TSS-style split, *not* Xert's numbers) |
| Xert's real engine | Waiting on Xert to enable the app (see `engine/XertNativeEngine.kt`) |

The engine sits behind `BucketEngine`, so Xert's engine replaces `StandInEngine` in
`EngineProvider` without touching the field or the ride logic.

## How it works

- **Before the ride** the extension calls `GET /oauth/v2/training/today` (`targets.remaining`) and
  `GET /oauth/v2/training_info` (signature) through the Karoo, which uses Wi-Fi or your phone.
- **During the ride** power is sampled once a second and pushed to the engine. No network needed.
- **Sign-in** opens Xert's login page in a WebView on the Karoo. Xert redirects to
  `http://127.0.0.1/callback?code=…`; the app catches that URL before it loads, swaps the code
  for tokens (PKCE, no client secret) and keeps the refresh token on the device.

## Build

Needs JDK 17 and the Android SDK (Android Studio installs both).

1. karoo-ext comes from GitHub Packages, which needs a GitHub token even though it's public.
   Create a classic token with `read:packages`, then add to `~/.gradle/gradle.properties`:
   ```
   gpr.user=YOUR_GITHUB_USERNAME
   gpr.key=ghp_...
   ```
2. The approved Xert client id is built in. To test with a personal one (`xa_…`), add
   to the same file as `XERT_CLIENT_ID=xa_...`.
3. `./gradlew assembleRelease` → `app/build/outputs/apk/release/app-release.apk`

On GitHub, `.github/workflows/build.yml` does all of this on every push, and on a `v*` tag publishes
a release with `magic-buckets.apk` and `manifest.json` (replace `OWNER/REPO` in
`app/src/main/res/values/strings.xml` with the repo so the Karoo can find updates).

## Put it on your Karoo (sideloading)

**Easiest, from a GitHub release:**
1. On your phone, open the Hammerhead Companion app with the Karoo paired and nearby.
2. Share the APK link (`https://github.com/OWNER/REPO/releases/latest/download/magic-buckets.apk`)
   to the Companion app (Share → Hammerhead), or paste it where Companion asks for an app link.
3. Confirm the install on the Karoo.

**With a USB cable (adb):**
1. On the Karoo: Settings → About → tap the build number 7 times, then enable USB debugging in
   Developer options.
2. Plug the Karoo into your computer and run `adb install -r magic-buckets.apk`.

**Then:**
1. Open **Magic Buckets** from the Karoo's app drawer. Tap *Sign in with Xert* (on Wi-Fi), or type
   today's targets. Turn on *Demo mode* to see it fill without riding.
2. Edit a ride profile page, add a field, choose **Magic Buckets**, and make it full-width and one
   row tall.
3. Start a ride. The buckets fill only while recording.

## Code map

```
app/src/main/kotlin/dev/magicbuckets/karoo/
  MagicBucketsExtension.kt  Karoo extension service (starts ride session, syncs Xert)
  MagicBucketsDataType.kt   the graphical data field (RemoteViews bitmap)
  RideSession.kt            ride state + 1 Hz power -> engine -> field
  engine/                   BucketEngine interface, StandInEngine, Xert engine placeholder
  xert/                     PKCE, OAuth + REST calls, JSON parsing
  ui/                       settings screen, sign-in WebView, field renderer
```

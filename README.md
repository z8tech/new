# Mothers BD – Android WebView App

Opens https://mothersbdsoft.com inside an Android app.

## What the app handles
- Login (mobile + PIN) – session cookies are saved, so users stay logged in
- New agent registration – NID front/back upload with **Camera or Gallery**
- Support Chat – **voice messages** (asks for microphone permission)
- Helpline link – fixes the site's `tel:Helpline-01924206090` link and opens the dialer
- Facebook group / YouTube / other websites – open in their own app or browser
- Pull-to-refresh, loading bar, "no internet" screen with Retry
- Back button goes to the previous page; press twice on the first page to exit
- File downloads go to the phone's Downloads folder
- mothersbdsoft.com links opened from other apps open inside this app

## Build the APK – Option A: GitHub (no Android Studio needed)
1. Create a new GitHub repository and upload everything in this folder.
2. Open the **Actions** tab → "Build APK" runs automatically (or press "Run workflow").
3. When it finishes (~5 min), open the run → download **MothersBD-apk** → install `app-debug.apk`.

## Build the APK – Option B: Android Studio
1. File → Open → choose this folder. Wait for Gradle sync.
2. Build → Build App Bundle(s) / APK(s) → Build APK(s).

## For Google Play
Build → Generate Signed App Bundle / APK → create a keystore (keep it safe!) → choose
**Android App Bundle (.aab)** → upload to Play Console.

## Things you may want to change
| What | Where |
|---|---|
| Website URL | `HOME_URL` in `app/src/main/java/com/mothersbdsoft/app/MainActivity.java` |
| App name | `app/src/main/res/values/strings.xml` |
| Main colour | `brand` in `app/src/main/res/values/colors.xml` |
| App icon | Android Studio → right-click `res` → New → Image Asset → choose your logo |
| Version | `versionCode` / `versionName` in `app/build.gradle` (increase for every Play update) |

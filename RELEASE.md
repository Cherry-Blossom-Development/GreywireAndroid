# Releasing GreywireAndroid

How to sign and build the app for Google Play. The upload key is Greywire's own;
never reuse the Prosaurus key (`breakroom-release.jks`).

## How signing works

Google Play uses **Play App Signing**: Google keeps the key that signs the app
people install, and we sign each upload with an **upload key**. If the upload key
is lost or leaked, Google can reset it from the Play Console (it takes a few days),
so losing it is recoverable, but keep it safe anyway.

The release build signs with the upload key only when `keystore.properties` exists
in the project root. Both it and the keystore are gitignored (`*.jks`,
`keystore.properties`) and must never be committed.

## 1. Create the upload key (once)

Run this yourself from the project root. It asks for a keystore password and your
name and organization; use a strong password and keep it in your password manager.

```powershell
& "C:\Program Files\Android\Android Studio\jbr\bin\keytool.exe" -genkeypair -v `
  -keystore greywire-upload.jks -alias greywire-upload `
  -keyalg RSA -keysize 4096 -validity 10000
```

Newer keytool versions use one password for the store and the key. If it asks for a
separate key password, press Enter to use the same one.

## 2. Create `keystore.properties` (once per machine)

In the project root, next to `settings.gradle.kts`:

```properties
storeFile=../greywire-upload.jks
storePassword=<the keystore password>
keyAlias=greywire-upload
keyPassword=<the key password, usually the same>
```

`storeFile` is relative to the `app` module, hence `../`.

## 3. Back it up

Copy `greywire-upload.jks` somewhere safe outside the repo (for example your
password manager as an attachment, or an encrypted drive), with the password next
to it. Another machine needs both files to build a release.

## 4. Check the release build (each release)

R8 minifies the release build, which can break code that only shows up at runtime
(it once crashed the QR scanner, see `app/proguard-rules.pro`). Before each release,
build `releaseTest`: the same minified build, signed with the debug key and pointed
at the environment in `environments/active.properties`:

```bash
./gradlew.bat assembleReleaseTest
adb install -r app/build/outputs/apk/releaseTest/app-releaseTest.apk
```

Sign in against the test backend and go through the tabs and the screens you changed.
For a crash, de-obfuscate the stack trace with the mapping file:

```bash
"$ANDROID_HOME/cmdline-tools/latest/bin/retrace.bat" app/build/outputs/mapping/releaseTest/mapping.txt crash.txt
```

## 5. Build the bundle

Raise `versionCode` (by 1 each upload) and `versionName` in `app/build.gradle.kts`,
then:

```bash
./gradlew.bat bundleRelease
```

The bundle is `app/build/outputs/bundle/release/app-release.aab`. Check it's signed
with the upload key (the alias and fingerprint should be Greywire's):

```bash
"C:/Program Files/Android/Android Studio/jbr/bin/keytool.exe" -printcert -jarfile app/build/outputs/bundle/release/app-release.aab
```

Keep `app/build/outputs/mapping/release/mapping.txt` for each release (Play Console
takes it under the release's app bundle explorer, so crash reports are readable).

Release builds always talk to production (`https://www.prosaurus.com/`).

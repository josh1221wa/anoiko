# Releasing the Android app

A release APK must be signed with one permanent key. Android only installs an update over an existing app when both are signed with the same key, so **losing the key means nobody can update**: they would have to uninstall, which deletes their streak. Never commit the key or its password.

The commands below are for Windows PowerShell, run from the repository folder.

## 1. Create the key (once)

`keytool` comes with Android Studio. Set the path to its `jbr` folder first if yours is elsewhere. It asks for a password: use a long one from your password manager.

```powershell
& "D:\Android Studio\jbr\bin\keytool.exe" -genkeypair -keystore "$HOME\anoiko-release.jks" -storetype PKCS12 -alias anoiko -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=Anoiko"
```

The name in the certificate is public, so it holds only the app's name.

## 2. Back up the key

Do this before the first release:

- Save the password in your password manager.
- Keep at least two copies of `anoiko-release.jks` away from this PC, for example as an attachment in your password manager and on a USB stick stored elsewhere.
- Note the fingerprint next to it, so you can recognise the right key later:

```powershell
& "D:\Android Studio\jbr\bin\keytool.exe" -list -v -keystore "$HOME\anoiko-release.jks" -alias anoiko
```

## 3. Build a signed release on your PC

Create `keystore.properties` in the repository folder. Git ignores it. Use forward slashes in the path, and write any `\` in the password as `\\`.

```properties
storeFile=C:/Users/YOU/anoiko-release.jks
storePassword=YOUR_PASSWORD
keyAlias=anoiko
```

Then build. The first command tells Gradle where Java is, and lasts until you close the terminal:

```powershell
$env:JAVA_HOME = "D:\Android Studio\jbr"
```

```powershell
.\gradlew.bat :apps:android:assembleRelease
```

The result is `apps/android/build/outputs/apk/release/android-release.apk`. If it's called `android-release-unsigned.apk`, the signing details weren't found.

Instead of the file you can set the environment variables `ANOIKO_KEYSTORE_FILE`, `ANOIKO_KEYSTORE_PASSWORD` and `ANOIKO_KEY_ALIAS`. They win over the file. If the key has a different password from the keystore, add `keyPassword` or `ANOIKO_KEY_PASSWORD`.

## 4. Let GitHub build releases (once)

The workflow `.github/workflows/android-release.yml` needs three repository secrets. The last two commands ask for the value: the keystore password, then the alias (`anoiko`).

```powershell
[Convert]::ToBase64String([IO.File]::ReadAllBytes("$HOME\anoiko-release.jks")) | gh secret set ANOIKO_KEYSTORE_BASE64
```

```powershell
gh secret set ANOIKO_KEYSTORE_PASSWORD
```

```powershell
gh secret set ANOIKO_KEY_ALIAS
```

## 5. Publish a version

1. Raise `versionCode` (by at least 1) and `versionName` in `apps/android/build.gradle.kts`, then commit and push.
2. Tag that commit with the same version and push the tag:

```powershell
git tag android/v1.0.0
```

```powershell
git push origin android/v1.0.0
```

GitHub then runs the tests, builds and signs the APK, checks the signature, and publishes it with its SHA-256 checksum as a GitHub Release. It stops if the tag and `versionName` differ or a secret is missing. Downloads are public only when the repository is. If a tag that already has a release is moved to a newer commit, the new build replaces that release's files once it succeeds. Do that only before anyone else has installed the version: otherwise raise the version.

## Google Play

If the app also goes to Google Play, new apps use Play App Signing. To let people switch between the GitHub and Play versions without uninstalling, choose to use this same key as the app signing key when you set it up. Otherwise Google signs the Play version with a different key.

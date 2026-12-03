# Git Pusher

Pushes a project from a `.zip` file to a GitHub repository, from a phone or a browser, without Git. It runs as a single HTML page (`web/index.html`) and as an Android app (`android/`) that shows the same page in a WebView.

## Features

- Five tabs with icons: Account, Repository, Files, Tag, Push.
- One header button cycles the theme: AMOLED, Dark, Light (saved, and the Android bars follow it).
- Add single files or whole folders to any path in the repository, on top of the zip or on their own (folder picking is native inside the app).
- Tag tab: send a tag alone or with the files, with an optional GitHub Release (title, notes, pre-release, draft).
- Optional build variable `OAUTH_CLIENT_ID` (repository Settings > Variables) bakes the OAuth Client ID into the app so nobody types it.
- Sign in with your GitHub account (device flow): the app shows an 8-character code, you enter it on GitHub's page and the account links with no token to type. It needs the OAuth App Client ID once (GitHub > Settings > Developer settings > OAuth Apps > New OAuth App, tick Enable Device Flow). The code login runs inside the Android app, because GitHub's login endpoints block browsers. In a plain browser use a Classic or Fine-grained token instead.
- Upload methods: Force push (one fresh commit), Smart update (changed and new files only, keeps history) and Add new files only.
- Commit message starts empty: write your own, or leave it empty and one is generated.
- Options: automatic removal of a single root folder, junk file filtering, optional deletion of files missing from the zip, preview of the changes, new repository creation and a custom commit author.
- Arabic and English interface. The token only goes to GitHub and is stored on the device only.

## Updating over an installed app

The app id is `com.ssxldev.gitpusher` and every build is signed with the fixed key in `android/keystore/gitpusher.jks`, and `versionCode` comes from `VERSION_CODE` (raise it with every release; Android refuses to install a lower one over a higher one). A new build installs over the old one as long as the old one was signed with the same key. Builds made before this key existed were signed with a random CI debug key, so uninstall those once.

## Build

The workflow `Build APK` (run title `v0.1.0`) builds the app and uploads `Git Pusher.apk` and `Git Pusher.html` as separate artifacts without zipping, so the APK downloads directly. The version comes from `VERSION`.

Locally: `cd android && gradle assembleDebug`. The page in `web/` is packaged into the app as an asset.

## Layout

- `icon.png` the app logo

- `web/index.html` the whole interface and logic
- `android/` the Android app (`MainActivity.kt` hosts the WebView, opens GitHub links in the browser and provides the file picker)
- `.github/workflows/build.yml` the build

# GitHub Auto-Update & Easy APK Release Guide

Black Browser includes an automatic GitHub update checker (`GitHubAppUpdater` + `AppUpdateDialog`) and two effortless ways to publish APK updates so users are automatically notified on their phones.

## How Users Receive Updates
1. When Black Browser starts (or when a user taps **Settings → App Updates (GitHub) → Check for App Updates**), the app checks your configured GitHub repository (`owner/repo`).
2. It checks **both**:
   - GitHub Releases API: `https://api.github.com/repos/<owner>/<repo>/releases/latest` (looks for any attached `.apk` asset), and
   - Raw manifest fallback: `https://raw.githubusercontent.com/<owner>/<repo>/main/update.json` (which points directly to your `.apk` in GitHub Releases or `APK_DOWNLOAD/`).
3. Whenever the remote `versionCode` or `versionName` is newer than the installed app, an **Update Available** dialog automatically opens showing release notes, file size, and a **Download Update APK** button.
4. Tapping **Download Update APK** downloads the `.apk` cleanly via Android `DownloadManager` with live progress, and then lets the user open the **Downloads** folder to install the update.

---

## Setting Your GitHub Repository
In the app, open **Settings → App Updates (GitHub) → GitHub Update Repository** and enter either:
- `your-username/your-repo`, or
- `https://github.com/your-username/your-repo`

You can also change `DEFAULT_GITHUB_REPO` in `GitHubUpdateModels.kt` before building your APK so every user gets your repository pre-configured out of the box.

---

## Publishing Updates + APK to GitHub (2 Easy Ways)

### Method 1: One-Command Local Build + APK Push
Run:
```bash
bash scripts/push_github_release.sh 1.0.1 2 "Bug fixes and faster browsing"
```
This automatically:
- Updates `versionName` and `versionCode` in `app/build.gradle.kts`
- Builds the `.apk` and copies it to `APK_DOWNLOAD/BlackBrowser-v1.0.1.apk` and `APK_DOWNLOAD/app-debug.apk`
- Updates `update.json` with version info, file size, and APK download URLs
- Commits the update + APK, tags `v1.0.1`, and pushes to GitHub.

### Method 2: Automatic GitHub Actions APK Release
Whenever you push a version tag (or trigger **Build & Publish Black Browser APK** from the GitHub Actions tab):
```bash
git tag v1.0.1
git push origin v1.0.1
```
GitHub Actions (`.github/workflows/release-apk.yml`) automatically builds the APK on GitHub's servers and attaches it to a new GitHub Release.

---

## APK Download Website (`index.html` + GitHub Pages)
A mobile-friendly download website is included at the repository root (`index.html`):
- Automatically loads the newest version, APK size, changelog, and direct `.apk` download link from `update.json` and GitHub Releases API (falling back to `APK_DOWNLOAD/app-debug.apk`).
- Includes a **বাংলা / EN** toggle and a 3-step Android APK installation guide.
- **Publish for free on GitHub Pages:** In your GitHub repo go to **Settings → Pages → Source: GitHub Actions** (or **Deploy from branch `main` / `(root)`**). Every update pushed with `scripts/push_github_release.sh` or `.github/workflows/deploy-website.yml` automatically updates the live download page.

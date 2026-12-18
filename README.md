# Starcast — 100% 離線 Android 星座運程 App

本專案為純原生 Android Studio 專案（Kotlin + `WebViewAssetLoader`），內建零外部 CDN 依賴的 Starcast 離線引擎，並透過原生 `MediaStore` 橋接直接把 JPG 與 PDF 報告儲存至手機相簿與下載資料夾。

---

## 方法一：免安裝 Android Studio，用 GitHub Actions 雲端自動編譯 APK（推薦）

專案已內建 `.github/workflows/build-apk.yml`，無需安裝 Android Studio 或本機 SDK，上傳至 GitHub 即可由雲端自動編譯出可直接安裝的 `Starcast-debug.apk`。

### 操作步驟
1. 解壓縮 `Starcast-Android-v2.zip`，進入 `Starcast-Android` 資料夾。
2. 在 GitHub 建立一個新的 Repository（公開或私人皆可）。
3. 將 `Starcast-Android` **裡面的所有檔案與資料夾**推送到該 Repository 的根目錄（確認根目錄直接看得到 `.github/`、`app/`、`build.gradle.kts`、`settings.gradle.kts`）：
   ```bash
   cd Starcast-Android
   git init -b main
   git add .
   git commit -m "Initial Starcast Android project"
   git remote add origin https://github.com/<你的帳號>/<你的倉庫名稱>.git
   git push -u origin main
   ```
   > 注意：若改用瀏覽器拖曳上傳，電腦檔案總管預設會隱藏以 `.` 開頭的 `.github` 資料夾（macOS 請按 `Cmd + Shift + .`，Windows 請勾選顯示隱藏項目），務必確認 `.github/workflows/build-apk.yml` 一併上傳，否則 GitHub 不會觸發自動編譯。
4. 打開 GitHub 專案頁面的 **Actions** 分頁，等待 **Build Starcast Android APK** 顯示綠色勾勾（約 2～4 分鐘）。
5. 點進該次執行紀錄，拉到最下方 **Artifacts** 區塊下載 `Starcast-APK-debug-...` 壓縮檔，解壓後將 `Starcast-debug.apk` 傳到 Android 手機即可直接安裝。

### 進階：手動觸發簽章 Release APK（選用）
若想編譯經過 R8 壓縮混淆的正式版 `Starcast-release.apk`，請先在 GitHub Repository 的 **Settings → Secrets and variables → Actions** 新增四組 Secrets：
- `KEYSTORE_BASE64`（將 `.jks` 或 `.keystore` 檔轉為單行 Base64：`base64 -i release.keystore | tr -d '\n'`）
- `KEYSTORE_PASSWORD`
- `KEY_ALIAS`
- `KEY_PASSWORD`

完成後於 **Actions → Build Starcast Android APK → Run workflow** 將 `build_type` 切換為 `release` 即可編譯已簽章正式版。

---

## 方法二：本機使用 Android Studio 編譯
- 需求：Android Studio 2025.2 以上、JDK 17
- 步驟：解壓後用 Android Studio 開啟 `Starcast-Android`，等待 Gradle 同步完成，點選 **Build → Build App Bundle(s) / APK(s) → Build APK(s)**。

## 離線與隱私設計
- `AndroidManifest.xml` 刻意不申請 `INTERNET` 權限，從作業系統層級保證零對外連線。
- 匯出 JPG 會存入 `Pictures/Starcast/`；匯出 PDF 會存入 `Download/Starcast/`，並支援系統原生分享。

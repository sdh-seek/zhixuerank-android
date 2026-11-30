# 用 GitHub Actions 出 APK

这台设备（iOS）编译不了 Java/Kotlin，所以 APK 必须在一台装了 JDK 的机器上生成。用 GitHub 免费 runner 最省事。

## 步骤

1. **建仓库**：GitHub 新建一个空仓库，例如 `zhixuerank-android`。
2. **上传本目录**：把 `android/` 里**全部内容**（含隐藏的 `.github/`）推到仓库根目录。

   ```bash
   cd android
   git init
   git add -A
   git commit -m "init: ZhiXueRank Android"
   git branch -M main
   git remote add origin https://github.com/<你的用户名>/zhixuerank-android.git
   git push -u origin main
   ```

3. **等构建**：进仓库 → Actions → 左侧 `build-apk` → 看最近一次 run。
   首次约 4–6 分钟（要下 Gradle + SDK）。绿色对勾 = 成功。
4. **下 APK**：run 页面底部 **Artifacts → ZhiXueRank-apk**，下载 zip，解压得到 `app-release.apk`。
5. **装到手机**：传到安卓机 → 允许「安装未知来源应用」→ 安装。

## 签名说明

CI 里用 `keytool` 现生成一个 keystore（口令 `zhixue123`），所以：

- 每次 run 生成的 APK 签名可能不同，**后装的会覆盖不了先装的**，得先卸载旧版；
- 想固定签名，把 keystore 转 base64 存进仓库 Secrets，改 workflow 里那一步即可；
- 这是自签名，仅供自己和同学在内网/个人设备装，无法上架任何商店。

## 关于「为什么不在本地构建」

`app/build.gradle.kts` 里的 `signingConfig` 从环境变量读 keystore，本地有 JDK + Android SDK 时也能直接
`./gradlew assembleRelease`，把 `KEYSTORE_PATH` 等四个变量设好即可。

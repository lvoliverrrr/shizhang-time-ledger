# HARDENING — 时账 TIME LEDGER 发布加固报告

日期：2026-12-16（初版）／2026-12-17（Windows 续作更新，对应最终交付包 APK `a31ed174…f123`、AAB `13f907bf…763b`、MSI `f29b9c00…f9cb`）　版本：v1.0.0

## 1. Android：R8 混淆 + 资源收缩

`androidApp/build.gradle.kts` release 构建类型：

```kotlin
isMinifyEnabled = true
isShrinkResources = true
proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
```

`gradle.properties`：`android.enableR8.fullMode=true`、`android.enableResourceOptimizations=true`。

`androidApp/proguard-rules.pro` 原则：**只保留序列化/Must 项，业务类名全部混淆**：
- `-keepattributes *Annotation*, InnerClasses, Signature, EnclosingMethod`
- kotlinx.serialization：仅保留 `data.**` 的 `Companion` / `serializer(...)` 与生成的 `$$serializer`
- `-assumenosideeffects android.util.Log { d(...); v(...) }` 移除未用调试日志
- 不保留任何 `ui.*`、`domain.*` 类

### 验证结果（dist/android 最终包，W6 复扫）

| 检查 | 结果 |
|---|---|
| `apksigner verify --verbose --print-certs` | **Verifies**；APK Signature Scheme **v2** true；签名者 `CN=ShiZhang TIME LEDGER, OU=ShiZhang, O=ShiZhang, L=Beijing, ST=Beijing, C=CN`；证书 SHA-256 `acc2204d5f370d7707bf67ed124e38d2ed25983f6149e382f0f2de668d33f0a8`（`w6_apksigner.txt`） |
| `aapt2 dump badging` | `package com.shizhang.ledger`，versionCode 1 / versionName 1.0.0，minSdk 26，targetSdk 35（`w6_aapt2_badging.txt`） |
| 权限 | `POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`SCHEDULE_EXACT_ALARM`、`WRITE_EXTERNAL_STORAGE (maxSdkVersion=28)`；**无 INTERNET**、无相机/定位/联系人；`DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` 为 androidx 自动添加（`w6_aapt2_permissions.txt`） |
| manifest 安全项 | `allowBackup=false`、无 `debuggable`、无 `usesCleartextTraffic`（`w6_aapt2_xmltree.txt`） |
| AAB 签名 | `jarsigner -verify` rc=0；`keytool -printcert -jarfile` SHA-256 `AC:C2:20:4D:…:F0:A8` ≡ APK 证书（`w6_jarsigner.txt`、`w6_keytool_aab.txt`） |
| 混淆效果（`secure/mapping/v1.0.0/mapping_v1.0.0.txt`） | 文件 202,269 行；`com.shizhang.ledger.*` 类映射 135 条；`ui.*`、`domain.*` 已重命名为 `l1.*`/`n1.*` 等短名；仅 `data.*` 序列化类、`android.MainActivity`、`android.AlarmReceiver`、`android.BootReceiver` 保留原名（Manifest 组件必需） |
| APK 内 `classes.dex` 中 `shizhang/ledger` 明文引用 | 21 处（仅保留类与注册元数据） |
| 敏感串扫描（最终 APK/AAB） | `PRIVATE KEY` 0；`TL_DEMO`/`seedHistory` 0；明文证书摘要 `acc2204d` 0（见 §3）；`dpapi1` 0（Android 无用）；`SZ1-` 2 处（`License.kt` 前缀解析需要）；`entitlement.vault`、`shizhang.entitlement.v1` 在；APK 81 文件、无 docs/原型/设计稿/mapping/test |
| 体积 | APK **3,206,134 B**；AAB **4,912,837 B** |

## 2. 许可码与密钥

- 算法：ECDSA P-256 + SHA-256（DER 编码），`SZ1-<b64url(payload)>.<b64url(sig)>`。
- **App 内只有公钥**（`LICENSE_PUBLIC_KEY_B64` 位于 `shared/.../domain/Platform.kt`）；私钥 `secure/license/shizhang_license_private.pem` 只在本机、`secure/` 被 `.gitignore` 排除，不进入任何安装包。
- 校验点（`domain/License.kt`）：前缀、两段 base64url、`v==1`、`product=="shizhang_pro"`、`licenseId` 非空、签名有效。
- 测试公钥 `TEST_PUBLIC_KEY_B64` 仅在 `commonTest` 中使用，release 包不引用。
- 单测 `LicenseTest` 18 条覆盖：合法码、错产品、错版本、旧 `issuedAt` 载荷、篡改 payload、篡改签名末位、篡改签名中位、空码/乱码等（静态向量 `secure/license/test_vectors.json`）。

## 3. 签名自校验（AppIntegrity，W4-A，D-24）

- `androidMain/.../AppIntegrity.kt`：`PackageManager.getPackageInfo(pkg, GET_SIGNING_CERTIFICATES)`（API 28+，含多签名/轮换历史；API 26/27 退 `GET_SIGNATURES`）取签名证书 SHA-256，与内置期望摘要比对；`BuildConfig.DEBUG` 直接返回 true。
- **期望摘要不以明文存 dex**：拆成两段 32 字节随机异或掩码的 base64 常量（A0、A1），运行时 `base64decode(A0) XOR base64decode(A1)` 还原 32 字节摘要（= `acc2204d…33f0a8`）。实测 dex：明文摘要 0 次；A0/A1 各 1 次；`AppIntegrity` 类名不在 dex（mapping 中 `com.shizhang.ledger.android.AppIntegrity -> l1.…`）。
- 失败处理（D-27，非阻断降级）：`HostBridge.isAppSignatureValid()` → `AndroidHost` override → `AppViewModel.integrityOk=false`；启动 toast「安装包校验未通过，Pro 功能已暂停」（2.4s）；`isPro = integrityOk && License.verify(...) != null`；`activateLicense`/`restorePro` 拒绝并提示「安装包校验未通过，Pro 激活与恢复已停用。」；ProSheet 红字说明；核心记账/计时/小票/月账本照常。桌面 `HostBridge` 默认 true（不适用）。
- 实测（MuMu 模拟器，W4-E）：用另一张测试证书重打包（`CN=Repack Test`）→ 安装启动 toast 出现 → 核心流程正常（主线 62s +1）→ ProSheet 红字 + 激活/恢复被停用 + EGG 无「存长图」→ files 无 vault、crash 0；换回真包恢复。
- 单测：`HardeningVmTest` 中 `integrityFailureDisablesProButKeepsCoreFlowAndData`、`integrityFailureWithValidVaultTokenStillNotPro`、`signatureRestoredReEnablesProOnNextLaunch`、`hostSignatureCheckDefaultsToTrue`。

## 4. Pro entitlement 加密仓（EntitlementVault，W4-B，D-25/D-26）

- 抽象：`shared/.../data/EntitlementVault.kt`（`load(): String?` / `save(token: String?)`）→ 授权码不再写入 `state.json`（`AppData.entitlement` 仅作旧稿迁移字段，迁移后置 null 并落盘抹除）。
- **Android `AndroidKeystoreVault`**：AndroidKeyStore alias `shizhang.entitlement.v1`，AES-256-GCM，每次随机 12 B IV；`filesDir/entitlement.vault` = base64(iv‖ct)，tmp+rename 原子写；解密异常/损坏返回 null（降级为未激活，不崩）。
- **Windows `DesktopEntitlementVault`**：JNA `net.java.dev.jna:jna-platform:5.14.0` 调 `Crypt32Util.cryptProtectData/cryptUnprotectData`（DPAPI，当前用户作用域）；文件 `%APPDATA%\ShiZhang\entitlement.vault`，内容 `dpapi1:` + base64；删 token 即删文件。非 Windows 或 DPAPI 异常退化 `obf1:` + base64(XOR 固定 24 字节 KEY) 的混淆信封（**非加密**，仅防肉眼明文，如实标注）。
- **`isPro` 永远验签**：`integrityOk && License.verify(token, licenseKey) != null`，不信任任何存储布尔；`restorePro` 每次重读 vault 再验签。
- 实测：
  - Android（W4-E）：真包 `input text <lic2>` 激活 → `entitlement.vault` 332 B（密文、不以 SZ1 开头）、state `entitlement:null`、`grep -c 'SZ1-'`=0；force-stop 冷启仍已激活；vault 覆写垃圾 → ProSheet 回输入态、恢复购买提示「没有找到有效的许可记录。」、crash 0；旧明文迁移进 vault 并抹除。
  - Windows（`DesktopEntitlementVault` 经 `VaultProbeKt`，混淆 jar）：`os=Windows 11 prefix=dpapi1 roundtrip=true plaintextInFile=false cleared=true`、`launch1 isPro=true stateHasPlaintext=false vaultPrefix=dpapi1 vaultFile=true`、`launch2 (from vault) isPro=true`、`tampered vault isPro=false`、`vmProbe: OK`；真实 exe 启动后明文稿迁移为 `dpapi1:` vault（591 B）、state 882 B 无 `SZ1-`。
- 单测：`HardeningVmTest` 10 条（签名/加密仓/旧稿迁移/损坏仓降级/篡改降级/恢复/下次启动重验）→ 总测试 202。

## 5. 桌面端（Windows / macOS）

- jpackage 生成独立运行时（jlink），无外部 Java 依赖；不发起任何网络请求（无网络库依赖）。
- **ProGuard 混淆（W4-F，D-23）**：`desktopApp/build.gradle.kts` `buildTypes.release.proguard { isEnabled=true; version="7.7.0"; obfuscate=true; optimize=false; joinOutputJars=false; configurationFiles.from(file("proguard-desktop.pro")) }`；规则保留 `com.shizhang.ledger.desktop.{MainKt,RenderScreensKt,VaultProbeKt}`、kotlinx.serialization 规则、JNA 规则（`-keep class/interface com.sun.jna.**`、`-keep class * implements com.sun.jna.**`）。`proguardReleaseJars` 后 `shared` 业务/UI 类重命名为 `com/shizhang/ledger/a/b…`，`desktopApp` 为 a–f + 三个入口类，`data.*` 保留原名。`optimize=false`（Compose 反射/内联风险）。
- 最终发布 MSI = `main-release` 混淆构建（W6 重出，47,958,885 B）；非混淆 `main\msi` 仅作中间产物。
- 实证：混淆 jar 跑 `RenderScreensKt` 15 屏与非混淆逐像素一致（W4 与 W6 各一次，diff=0）；混淆 jar 跑 `VaultProbeKt <lic>` 全链路 OK；真实 exe 启动 TODAY 正常、DPAPI 迁移；MSI 静默装/卸 rc=0、卸载后安装目录/快捷方式清空、`%APPDATA%\ShiZhang` 保留。
- macOS DMG：ad-hoc 签名（`codesign --force --sign -`），未公证；首次打开需右键-打开（`release/store/macos_direct/README.md`）。本轮未重编（SHA 不变）。

## 6. 发布构建流程安全

- `keystore.properties`、`secure/`、`local.properties` 均在 `.gitignore`；CI 通过 GitHub Secrets 注入 keystore（`.github/workflows/build-android.yml`），release workflow 只创建 **draft** release（本轮未在 GitHub 实跑）。
- `.env.example` 仅模板，不含真实凭据。
- mapping 已移出 `dist/`，只在 `secure/mapping/v1.0.0/`；归档脚本排除 `secure/`。
- 建议 Owner：立即离线备份 `secure/keystore`、`secure/license`、`secure/mapping` 与密码；不要提交到任何仓库。

## 7. 局限（如实说明）

- 未做代码级防篡改 / 完整性校验下沉（Root 检测、Dex 自校验、Play Integrity）；离线许可码无法防「一码多用」；如需可后续加设备指纹绑定或联网激活。
- 未做第三方商业壳加固（乐固/梆梆等）。
- Windows MSI 未 Authenticode 签名；Android APK 签名 v2 而非 v3/v4；AAB 由 Play 重签上传密钥场景未定。
- 非 Windows 桌面的 vault 退路 `obf1:` 只是混淆不是加密。
- 桌面混淆仅做类名混淆（`optimize=false`），不防动态调试/内存 dump。
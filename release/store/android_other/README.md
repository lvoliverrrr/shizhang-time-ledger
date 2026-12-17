# 其他 Android 渠道（华为/小米/OPPO/vivo/应用宝/三星）

- 与 Google Play 版使用**同一个签名 APK**（`dist/android/时账_TIME_LEDGER_v1.0.0.apk`），无需重新构建。
- 各渠道主要差异：
  1. **隐私合规**：国内商店要求"隐私政策弹窗/链接"与"权限申请时机说明"。本应用不采集个人信息、不联网，可在渠道后台的隐私声明里直接勾选"不收集个人信息"；权限说明复制 `../common/privacy_policy_zh.md` §3 表格。
  2. **应用内购买**：国内商店（华为/小米/OPPO/vivo）要求数字商品走其支付 SDK；本版本 Pro 为离线许可码激活，不上架渠道内购，渠道后台"是否含内购"勾"否"。
  3. **包名**：`com.shizhang.ledger`（全渠道一致，便于统一升级）。
  4. **加固**：已用 R8 混淆（见 `docs/HARDENING.md`）。若渠道强制要求第三方加固（如腾讯乐固/360 加固），可对 APK 二次加固；但二次加固会改变签名，需从加固平台下载后重新签名或让加固平台代签（使用 `keystore.properties` 同一 keystore）。
  5. **软著/版号**：个人开发者上架国内商店一般需软件著作权证书（约 30–60 天）。建议先用 Google Play / 直接分发 APK 上架，后续补齐。
- 上架文案：复用 `../common/listing_zh.md`，截图复用 `../common/screenshots_1080x1920/`。

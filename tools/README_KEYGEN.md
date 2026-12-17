# 时账 Pro 许可码签发工具（tools/license-keygen）

离线 ECDSA P-256（SHA-256, DER 签名）许可码生成/校验工具。
- 源码：`tools/src/main/kotlin/com/shizhang/ledger/tools/LicenseKeygen.kt`
- 应用端校验：`shared/src/commonMain/kotlin/com/shizhang/ledger/domain/License.kt`
- 签发只在本机进行；私钥文件永不进入 APK / DMG / 仓库（`.gitignore` 已含 `secure/`）

## 用法

```bash
# 1. 签发（默认 edition=desktop；可用 --edition desktop|android|all 标注，App 目前不强制区分）
scripts/issue_license.sh --id SZ-20261216-0001
scripts/issue_license.sh --id SZ-20261216-0002 --edition android
scripts/issue_license.sh --id 张三 --edition all

# 2. 本机验签（INVALID 时退出码为 1）
scripts/issue_license.sh verify "SZ1-xxxxxxxx.xxxxxxxx"
# 指定其他公钥（如测试公钥）：
./gradlew :tools:licenseKeygen --args="verify SZ1-... --pub MFkwEwYH..."

# 3. 只看载荷不解签
scripts/issue_license.sh inspect "SZ1-xxxxxxxx.xxxxxxxx"

# 4. 生成新密钥对（仅初始化项目/轮换密钥时用；输出到指定目录，不会自动覆盖 secure/）
./gradlew :tools:licenseKeygen --args="keygen /tmp/new_keys"
```

`issue` 也可显式指定私钥与签发时间：
`SHIZHANG_LICENSE_PRIVATE_KEY=secure/license/shizhang_license_private.pem ./gradlew :tools:licenseKeygen --args="issue --id SZ-001 --edition desktop --issued-at 1797437598261"`（或 `--key <pem>`）

## 许可码格式
`SZ1-<base64url(payload)>.<base64url(signature)>`
- payload：`v=1&product=shizhang_pro&edition=<desktop|android|all>&issuedAt=<毫秒>&licenseId=<非空 id>`
- 签名：对 payload 的 UTF-8 字节做 `SHA256withECDSA`（P-256，DER），base64url 无填充
- 应用端 `License.verify(code)` 校验：前缀 `SZ1-`、两段 base64url 可解、`v == 1`、`product == "shizhang_pro"`、`licenseId` 非空、ECDSA 验签通过。
- 说明：`edition` 与 `issuedAt` 只做展示/审计，不参与放行判断，也没有有效期字段（永久有效）。这是有意的简化，已记入 `docs/KNOWN_ISSUES.md`。

## 密钥与备份
- 生产私钥：`secure/license/shizhang_license_private.pem`（PKCS#8, EC P-256）；对应公钥硬编码在 `shared/.../domain/Platform.kt` 的 `LICENSE_PUBLIC_KEY_B64`：
  `MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEQaJuX0MsMx4VWMQVN4A89P4KT+earKaIGacOYOfCRCsv2xE0apa7lA3DRUNb/iUF14zpKaTH4sksRZB0tn7lWg==`
- 测试私钥：`secure/license/test_private.pem`（PKCS#8）；测试公钥 `TEST_PUBLIC_KEY_B64` 仅用于 `commonTest` 的 `LicenseTest`（静态测试向量见 `secure/license/test_vectors.json`）。
- **务必备份** `secure/` 整个目录到离线介质；私钥丢失后只能换钥并发新版本，旧码作废。

## 销售流程建议（零开发）
用户在爱发电 / 微信 / Lemon Squeezy 下单并付款 → 你在本机运行
`scripts/issue_license.sh --id <订单尾号> --edition all` → 把 `license: SZ1-...` 发回用户 → 用户在 App 内「关于 → 许可码」粘贴激活。
同一条码可在用户多台设备激活（无联网校验，无法限制设备数）。

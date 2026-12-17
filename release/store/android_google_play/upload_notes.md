# Google Play Console 上架步骤（需 Owner 账号，约 30–45 分钟）

> 本机已生成全部可提交物料；因用户睡觉，账号注册与 Play Console 操作留给 Owner 起床后执行（注册需要手机号+信用卡，无法代办）。

## 0. 已备物料（本目录与 ../common）
| 物料 | 路径 |
|---|---|
| 签名 AAB（推荐上传给 Play） | `dist/android/时账_TIME_LEDGER_v1.0.0.aab`（5,073,101 B / 约 5.1 MB，W13 定稿，SHA-256 `5b3f7d15…c881`） |
| 签名 APK（侧载/测试） | `dist/android/时账_TIME_LEDGER_v1.0.0.apk`（3,271,670 B / 约 3.3 MB，W13 定稿） |
| 混淆映射（若启用 Play 崩溃堆栈反混淆） | `secure/mapping/v1.0.0/mapping_v1.0.0.txt`（敏感，未入库/不在 dist；在 Play Console → 发布详情 → 反混淆上传） |
| 高清图标 512×512 | `release/store/android_google_play/icon_512.png` |
| Feature graphic 1024×500 | `release/store/android_google_play/feature_graphic_1024x500.png` |
| 手机截图 1080×1920（12 张，W13 已同步为最新静态图） | `release/store/android_google_play/screenshots/` |
| 中英文文案 | `../common/listing_zh.md`、`listing_en.md` |
| 发布说明 | `../common/release_notes.md` |
| 隐私政策 | `../common/privacy_policy_zh/en.html`（需托管为 https URL） |
| 数据安全答案 | `../common/data_safety_answers.md` |
| 内容分级答案 | `../common/content_rating_answers.md` |

## 1. 注册开发者账号
1. 打开 https://play.google.com/console ，用 Google 账号注册开发者账号；一次性注册费 **$25**（需信用卡）。
2. 完成身份验证（个人：身份证/护照+地址；组织：DUNS）。通常 1–3 天。
3. 新个人账号要求：至少 12 名测试者连续 14 天测试（2023 年后新规），若走个人账号需先建 Internal testing → 12 名测试者 → 申请正式发布；组织账号无需。

## 2. 创建应用
1. App name：`时账 TIME LEDGER`；默认语言：中文（简体）→ 再添加 English。
2. App or game：App；Free or paid：Free。
3. 声明：无广告、含应用内购买（若上线 Pro 支付）、不是新闻应用、目标受众 18+ 或 13+（不含儿童）。

## 3. 填写商店详情（Store listing）
- 从 `listing_zh.md` 复制「应用名称 / 简短说明 / 完整说明」；English 用 `listing_en.md`。
- 上传 icon_512.png、feature_graphic_1024x500.png、8 张以上截图（12 张已备）。
- 隐私政策 URL：需 https。**托管建议**：把 `common/privacy_policy_zh.html` 放到 GitHub Pages / Cloudflare Pages / 任意静态托管，得到 URL 填入。

## 4. 数据安全 & 内容分级
- Data safety 按 `data_safety_answers.md` 逐题选"No / Not collected"。
- Content rating 按 `content_rating_answers.md` 填，预期 Everyone/3+。
- Ads：No；App access：All functionality available without special access。

## 5. 发布轨道
1. 上传 AAB：Release → Production → Create new release → 上传 `时账_TIME_LEDGER_v1.0.0.aab`。
2. 选择「由 Google 管理签名」（推荐，保持上传密钥 keystore 备份见 `secure/keystore/README_CREDENTIALS.txt`）。
3. 上传反混淆文件 `secure/mapping/v1.0.0/mapping_v1.0.0.txt`。
4. 填写 release notes（`release_notes.md`）。
5. 首次建议先走 Internal testing → Closed testing（如个人账号需 12 人 14 天）→ Production 送审。
6. 审核通常 1–7 天。

## 6. 关于 Pro 支付（二选一，见 docs/DECISIONS.md D-06）
- **方案 A（当前实现，零改动）**：Pro 通过离线许可码激活（例如在爱发电/ Lemon Squeezy/ 微信收款后手动发码，用 `scripts/issue_license.sh` 生成），Play 版只把 Pro 当作附加赠品，Play Console「应用内购买」选 No；商店文案保留"Pro 一次买断"并注明"许可码激活"。适合先上架、不接 Play 结算。
- **方案 B（需发版）**：接入 Google Play Billing 一次性商品 `shizhang_pro`，把 `AppViewModel` 的 `activateLicense` 路径接 Billing 购买结果（`MONETIZATION` 开关已在代码中预留），需另发一版。此时 In-app purchases 选 Yes 并填写商品。

## 7. 注意
- 勿在评论区刷评/买评；勿在标题堆"最好"等词；勿用他人商标。
- 支持邮箱占位符 `support@example.com` 必须替换成真实邮箱（见 `../common/support_email_TODO.md`）。
- APK/AAB 已混淆、已签名；keystore 与密码请离线备份，丢失无法更新。

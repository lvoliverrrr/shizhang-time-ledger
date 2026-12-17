# Google Play · 数据安全表单填写答案（Data safety）

依据：本应用无 INTERNET 权限、无 SDK、无账号、无网络请求。以下为 Play Console 问卷逐题答案。

| 问题 | 答案 |
|---|---|
| Does your app collect or share any of the required user data types? | **No**（不收集、不共享任何数据类型） |
| Is all of the user data collected by your app encrypted in transit? | N/A（没有数据离开设备） |
| Do you provide a way for users to request that their data is deleted? | 用户卸载应用即删除全部数据；无需请求流程。可在说明中注明"数据仅存于本机，卸载即删除" |
| Data types — Location / Personal info / Financial info / Health / Messages / Photos & videos / Files & docs / Calendar / Contacts / App activity / Web browsing / App info & performance / Device or other IDs | 全部 **Not collected / Not shared** |
| Is data collected optionally or required? | N/A |
| Is data ephemeral? | N/A |
| Is data processed ephemerally? | N/A |

## 权限与数据安全声明一致性检查
- `AndroidManifest.xml` 权限：`POST_NOTIFICATIONS`、`RECEIVE_BOOT_COMPLETED`、`SCHEDULE_EXACT_ALARM`、`WRITE_EXTERNAL_STORAGE(maxSdkVersion=28)`；**无 INTERNET**。
- 应用保存的图片直接写入用户相册，不经过任何服务器。
- 许可码校验为本地 ECDSA 校验，无联网。
- 隐私政策 URL：需先在 Play Console 填写真实可访问的 https 链接（见 upload_notes.md「托管」。

## 商店设置核对
- App category：Tools / Lifestyle（建议 Tools）
- Ads：**No ads**
- In-app purchases：**Yes**（一次性数字商品「TIME LEDGER Pro」，若通过 Play 结算；本版本 Pro 以离线许可码激活，如暂不接入 Play Billing 可在声明中写"无应用内购买"，见 DECISIONS.md D-06）
- Target audience：18+（或 13+，不含儿童）
- Content rating 问卷：见 content_rating_answers.md

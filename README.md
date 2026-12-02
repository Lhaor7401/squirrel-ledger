# 松鼠记账（Squirrel Ledger）

一个不上架、自己装也发给朋友装的安卓自动记账 App。思路和熊猫记账一样：付款后自动记一笔，你只需要点一下分类确认。区别是这里**不读屏幕、不要求 root**，只通过系统「通知使用权」读微信、支付宝、云闪付的支付通知。

数据 100% 存在本机 SQLite，没有服务端，没有账号，没有联网。

## 已实现

- 支付通知监听：微信、支付宝、云闪付、工商 / 招商 / 建设银行（白名单，其他应用通知一律不读）
- 金额、收支方向、商户自动提取，并按关键词自动归类
- 10 分钟去重，避免同一条通知重复入账
- 抓到账单发一条本地提醒，点开就是确认页；确认后才计入统计，误识别可直接忽略
- 首页：本月支出 / 收入 / 结余、待确认列表、最近记录；点顶部月份直接弹日历跳到任意月份
- 手动记账、修改、删除，收支两套分类
- 统计页：按月分类排行（占比条）
- 筛选页：时间（全部 / 本月 / 近 1-3 个月 / 今年）、金额（10 元以下、50 元以下、100 元以下、100-500、500 以上）、收支类型、用途多选，实时显示笔数与合计
- 设置页：开关自动记账、权限状态、导出 CSV、清空数据

## 编译

需要 JDK 17、Android SDK 34。

```bash
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew assembleRelease
```

产物在 `app/build/outputs/apk/release/app-release.apk`。

没有 `keystore/squirrel-release.jks` 时会自动退回 debug 签名，能装能跑，但**每次换机器编译出的签名不同，会导致已装用户无法覆盖升级**。正式发给别人之前，务必固定一个 release keystore（见下文）。

也可以在 GitHub Actions 里点 `Build APK` 工作流，产物在 Actions 的 artifact 里下载。

## 手机端开启（这一步决定能不能用）

1. 安装后打开 App，首页顶部会出现「通知使用权未开启」的提示。
2. 点提示进入系统「通知使用权」页面，勾选「松鼠记账」。
3. 安卓 13 及以上，侧载安装的 App 如果在该页面里置灰打不开：回到「设置 → 应用 → 松鼠记账」，点右上角菜单里的「允许受限设置」，再回来勾选。
4. 小米 / 华为 / OPPO / vivo：给 App 开「自启动」，省电策略设为「无限制」，并在最近任务里锁定后台，否则监听会被系统冻结。
5. 保证微信、支付宝在系统通知设置里开启「显示详情」，否则通知里没有金额，识别不到。

## 分发

- 渠道：GitHub Releases 挂 APK；国内朋友下载慢，建议同时在 Gitee 建镜像仓库发 Release，或在蓝奏云放一份。
- 签名：`keytool -genkey -v -keystore keystore/squirrel-release.jks -alias squirrel -keyalg RSA -keysize 2048 -validity 36500`，密码通过 `KS_PASS` / `KS_ALIAS` 环境变量传给 Gradle。keystore 只在本地保存，已加入 `.gitignore`。
- 升级：后续版本必须用同一个 keystore 签名，朋友才能直接覆盖安装、不丢数据。

## 识别规则在哪改

`app/src/main/java/com/squirrel/ledger/parse/PayParser.kt`

- `SUPPORTED`：支持哪些 App 的包名
- `amountRegexes`：金额提取，按顺序降级匹配
- `merchantRegexes`：商户名提取
- `categoryRules`：关键词到分类的映射

支付 App 改版后如果识别率下降，基本就是改这个文件里的几组正则，不用动其他代码。

## 隐私

- 只读白名单应用的支付通知，通知原文最多保留 200 字用于排查识别问题
- 数据不上传、不联网、无第三方 SDK
- 卸载前先在设置页导出 CSV

## 后续可以加

- 无障碍服务兜底：通知被系统隐藏时读支付结果页
- 截图 OCR：作为第三条采集通道
- 预算与超支提醒
- 多账本、月度报表导出图片
- 桌面小组件

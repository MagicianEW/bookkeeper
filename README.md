# 简单记账 SimpleBookkeeper

> 一款轻量、简洁、注重隐私的 Android 个人记账应用，支持收入/支出管理、储蓄追踪、WebDAV 云端同步

**版本**：v0.4.9　｜　**最低系统**：Android 12（API 31）

[English](README.en.md) ｜ [繁體中文](README.zh-TW.md)

---

## 主要功能

### 📒 账本
- 按自然月记录每笔收入 / 支出，支持月份前后切换
- 每笔记录包含：金额、分类、付款方式、日期、备注
- 支持付款方式：微信 / 支付宝 / 现金 / 银行卡等
- 点击记录进入编辑页，数据自动回填，右上角可删除记录

### 🔁 订阅与定期收入
- 记账页切换到「支出 / 订阅」或「收入 / 定期收入」，选择周期后保存即记下首期账目
- 支持 5 种周期：每周、每月、每年、每 30 日、每 360 日
- 到达周期时自动在账本写入一笔对应类型的记录；只记当前到期的一期，不补记错过的历史期数
- 月度按首期「日」固定每月同一天（如 31 日在短月记月末、次月回到 31 日）；年度 2/29 起算时在无 2/29 的年份记 2/28
- 设置 → 订阅与定期收入可进入**管理页**：按全部 / 订阅 / 定期收入筛选，编辑金额、下次收/付款日期、周期、分类、收/付款方式与备注，暂停/恢复或终止规则
- 修改日期会同步调整后续每期的收/付款日；若所选日期已过，则从下一周期开始，编辑本身不会立即入账
- 自动生成的账目与普通账目完全一致，不做特殊标记；终止规则后已生成的账目保留
- 规则随备份 `recurring_rules.csv` 一起导出/导入（含暂停状态）

### 🏦 储蓄
- 独立储蓄管理模块，追踪银行账户实际存款
- 支持储蓄存入与支取，自动计算余额
- 取出金额不可超过当前余额
- _规划中：年储蓄趋势曲线_

### 📊 统计
- 按年展示年收入、年支出、年结余
- 年份切换自动收敛到有数据的年份范围
- 展示该年全部明细记录，点击可跳转编辑
- _规划中：月度收支汇总、分类占比图表、年储蓄、点击图表条目联动_

### 🔍 搜索
- 四维度模糊搜索：时间范围 + 金额范围 + 分类 + 备注关键词
- 分类筛选横向滚动，支持全部自定义分类
- 结果实时更新，支持点击跳转编辑

### 🌐 多语言
- 支持简体中文、繁體中文、English 三种语言
- 跟随系统 / 手动切换
- 界面文字均已国际化（含账目行内的付款方式）
- _切换语言后需重启应用生效_

### 🎨 外观
- 支持浅色 / 深色 / 跟随系统三种主题模式
- 适配手机（底部导航栏）与平板（侧边 NavigationRail）

### ⚙️ 设置
| 功能 | 说明 |
|------|------|
| 密码保护 | 设置至少 6 位数字/字母密码，下次启动需验证 |
| 生物识别 | 支持指纹 / 面容解锁（硬件不支持时自动隐藏），关闭时需密码验证 |
| 数据库加密 | SQLCipher AES-256 全库加密，密钥由 Android Keystore 托管 |
| WebDAV 云同步 | 配置私有云服务器，账目自动备份到云端并保留历史版本（支持 HTTP / HTTPS） |
| WebDAV 安全 | 服务器证书默认严格校验；自签名证书需在配置中显式开启信任。HTTP 允许使用但会以明文传输凭据，界面会给出提示 |
| 数据导出/导入 | 加密 ZIP 格式，支持完整数据迁移（含订阅规则 `recurring_rules.csv`），密码与应用锁统一 |
| 导出日志 | 导出运行日志文本，便于排查同步问题 |
| 订阅与定期收入 | 管理页查看 / 编辑 / 暂停 / 终止自动记账规则 |
| 分类管理 | 查看 / 删除自定义分类（删除前提示该分类下的记录数） |
| 语言切换 | 简体中文 / 繁體中文 / English / 跟随系统 |
| 主题模式 | 浅色 / 深色 / 跟随系统 |

---

## 默认分类

| 类型 | 分类 |
|------|------|
| 支出 | 餐饮、交通、购物、住房、娱乐、医疗、教育、通讯、其他支出 |
| 收入 | 工资、理财、兼职、礼金、其他收入 |

> 可在记账页或设置页自由添加自定义分类。

---

## 云端同步

采用 **WebDAV 协议**，兼容主流私有云（Nextcloud、坚果云、群晖等）。

**同步机制：**
1. 每次记账变更后触发一次上传（连续保存会合并为一次）
2. 上传前把当前账目导出为 ZIP，先将云端旧文件重命名为带日期的历史版本
3. 云端最多保留 4 个历史版本 + 1 个当前版本
4. 支持 WorkManager 后台定时自动同步（每15分钟）
5. 支持 HTTP 与 HTTPS；使用 HTTPS 时服务器证书默认严格校验，自签名证书需在配置中显式开启信任

> ⚠️ 当前为**单向备份**：上传会直接覆盖云端文件，不做差异比较。多设备同时使用时，后台同步可能覆盖另一台设备刚上传的数据。
> _规划中：内容哈希差异检测、冲突提示与手动选择保留哪一端_

**配置路径：** 设置 → WebDAV 同步 → 配置服务器地址、用户名、密码

**数据导出格式：**
- ZIP 压缩包内含各数据表的 CSV 与 meta.json
- 可选 AES-256 加密，加密密码与应用锁密码统一
- 支持导入恢复，兼容跨设备数据迁移

---

## 隐私与安全

- 所有数据**仅存储在本地**，不依赖任何第三方云服务
- 云同步完全由用户自主配置，默认关闭
- 密码使用哈希存储（DataStore），不明文保存
- 可选生物识别二次验证
- **数据库加密**：SQLCipher AES-256 加密，密钥由 Android Keystore 管理，存储于 EncryptedSharedPreferences
- 关闭生物识别需要密码二次验证

---

## 技术栈

| 层级 | 技术 |
|------|------|
| 语言 | Kotlin 2.0 |
| UI | Jetpack Compose + Material3 |
| 数据库 | Room（WAL 模式）+ SQLCipher 加密 |
| 配置存储 | DataStore Preferences |
| 网络 | OkHttp 4（WebDAV） |
| 后台任务 | WorkManager |
| 安全 | Biometric API + Security Crypto + SQLCipher |
| 架构 | MVVM（ViewModel + Flow + Repository） |
| 国际化 | 3 套 strings.xml（简中/繁中/英文）+ 运行时切换 |
| 适配 | 手机（底部导航栏）+ 平板（侧边 NavigationRail） |

---

## 下载

前往 [Releases 页面](https://github.com/MagicianEW/bookkeeper/releases) 下载最新版本。

| 产物 | 说明 |
|------|------|
| `app-debug.apk` | 调试版，已用调试证书签名，可直接安装体验全部功能 |
| `app-release-unsigned.apk` | 发布版（已做 R8 压缩与资源裁剪，体积约 10M），**未签名**，需自行签名后才能安装 |

> release 版未附带签名证书，因此无法直接安装。若要自行签名，可使用 Android Studio 的
> **Build → Generate Signed Bundle / APK**，或用 `apksigner` 工具签名。

---

## 构建方式

**环境要求：**
- Android Studio Hedgehog 或更高版本
- JDK 17+
- Android SDK API 35

**步骤：**

```bash
# 克隆项目
git clone https://github.com/MagicianEW/bookkeeper.git
cd bookkeeper

# 生成 local.properties（指向 SDK 路径）
echo "sdk.dir=/path/to/Android/sdk" > local.properties

# 编译 Debug APK
./gradlew assembleDebug

# APK 输出路径
app/build/outputs/apk/debug/app-debug.apk
```

---

## 版本历史

| 版本 | 说明 |
|------|------|
| v0.4.9 | **订阅与定期收入 + 16KB 页对齐**：支出新增「订阅」、收入新增「定期收入」，支持每周/每月/每年/每30日/每360日周期，到期自动记账且只记当前一期不补历史；新增独立管理页，可调整金额、下次收/付款日期、周期、分类、收/付款方式与备注，支持暂停/恢复与终止；月订阅月末与 2/29 按锚点日收敛；备份 `recurring_rules.csv` 含规则与暂停状态；统一密码最小长度为 6 位并修正文案；迁移至 sqlcipher-android 并关闭旧式 .so 压缩打包，解决 Android 16KB 页对齐提示 |
| v0.4.8 | **版本号显示修复 + CI 稳定性**：修复启动页与关于页把版本号显示成 `vv0.4.7` 的双 v 前缀（`versionName` 本身已带 v 前缀，UI 又拼了一次），新增统一的 `AppVersion` 工具类并补充单元测试；修复 GitHub Actions 因阿里云镜像对 KSP 插件返回 502 而失败的问题（Gradle 遇 5xx 会直接中止解析，改用 `exclusiveContent` 将 KSP 独占到官方源）；移除代码审查报告中的本机绝对路径 |
| v0.4.7 | **代码审查修复（数据安全与准确性）**：修复密码盐 hex 解码吞掉前导零，导致约 1/256 用户设置密码后永久无法解锁（附 5000 次随机盐往返回归测试）；修复金额用 `Double` 换算静默少记 1 分（如 19.99 记成 19.98）；修复保存按钮一次误点后永久失效；修复数据导入/云恢复后应用崩溃退出（根因是 SQLCipher `SupportFactory` 首次打开后会清除内存密钥，不可复用）；修复导入导出中备注含换行导致记录被拆行、旧格式记录被静默丢弃；WebDAV 恢复 TLS 证书校验（自签证书改为需显式开启信任并二次确认）；账目行新增付款方式展示（v0.4.6 引入但一直未显示）；修复英文界面预置收付款方式重复出现；统一三处日期选择器时区；修复搜索收集器泄漏与年份列表不刷新；移除无用存储权限并关闭数据备份；新增 GitHub Actions CI 与 Room schema 导出 |
| v0.4.6 | **代码审查修复 + 自定义收/付款方式**：修复搜索结果不更新问题（Flow改为collect）；数据导入添加事务保护；同步时密码存储损坏时主动报错；EncryptedSharedPreferences实例缓存优化；getAllYears改为suspend；SimpleDateFormat提取为顶层常量；年份选择增加边界保护；密码最小长度从4位改为6位；hexToBytes有符号字节修复；WorkManager同步策略改为UPDATE；AppLogger流式读写；MainViewModel lazy初始化优化；**新增自定义收/付款方式功能**，支持添加、删除、导入导出备份 |
| v0.4.4 | **UI 优化与键盘适配**：主题模式和语言选项改为下拉菜单；修复虚拟键盘遮挡输入框问题；修复 HomeScreen 日视图卡片间距 |
| v0.4.3 | **安全性与稳定性增强**：密码哈希升级为 PBKDF2；WebDAV 凭据迁移至 EncryptedSharedPreferences；重构 MainViewModel 为 TransactionViewModel、SyncViewModel、SavingsViewModel；移除 runBlocking 调用；缓存可用年份避免重复数据库查询；WebDAV SSL 支持改进；新增 PasswordManager 单元测试 |
| v0.4.2 | **重构同步/导出为 CSV+ZIP 方案**：使用 Zip4j AES-256 加密；优化数据同步和导出流程 |
| v0.4.1 | 开屏页应用名国际化 + 英文应用名修正 |
| v0.4.0 | **架构重构 + 国际化**：回归单库架构（bookkeeper.db 含 Transaction + Category + Saving 三表）；新增储蓄管理模块；新增 i18n 多语言支持（简中/繁中/英文）；新增主题模式切换（浅色/深色/跟随系统）；数据导出改为加密 ZIP 格式；修复生物识别指纹弹窗不弹出（BiometricScheduler 队列堆积 + Activity onPause 自杀问题）；修复语言切换无限循环；版本号统一管理 |
| v0.3.9 | 修复分类丢失问题 - MetaDatabase onCreate 中使用同步 SQL 插入默认分类 |
| v0.3.8 | 修复应用重启后分类丢失问题；新增应用开屏页面；新增刷新按钮；修复搜索状态异常 |
| v0.3.7 | 修复 SyncWorker 单例冲突导致的数据库连接泄漏；修复跨年搜索失效；修复密码哈希安全性（PBKDF2+盐值） |
| v0.3.6 | SQLCipher AES-256 数据库加密；修复 WebDAV 多项问题；关闭生物识别增加密码二次验证 |
| v0.3.5 | 修复 WebDAV 同步空数据库问题；优化同步冲突处理逻辑 |
| v0.3.0 | 数据库按年分库 + 元数据库架构；WebDAV 多文件同步+MD5校验 |
| v0.2.x | 基础功能迭代：记账、搜索、统计、同步、日志、导入导出 |
| v0.1.0 | 初始版本，核心记账、搜索、统计功能 |

---

## 目录结构

```
app/src/main/java/com/simplebookkeeper/
├── BookkeeperApp.kt           # Application 入口
├── crypto/
│   └── DatabaseEncryption.kt   # SQLCipher 密钥管理（Android Keystore）
├── data/
│   ├── AppDatabase.kt         # Room 数据库（Transaction + Category + Saving + PaymentMethod + RecurringRule，v8）
│   ├── DatabaseManager.kt     # 数据库管理器
│   ├── DataExporter.kt        # 加密 ZIP 导入/导出（含 recurring_rules.csv）
│   ├── RecurringTransactionProcessor.kt  # 到期订阅 / 定期收入自动记账
│   ├── dao/                   # TransactionDao, CategoryDao, SavingDao, RecurringRuleDao
│   ├── model/                 # Transaction, Category, Saving, RecurringRule
│   └── repository/            # TransactionRepository, SavingRepository, SettingsRepository, RecurringRuleRepository
├── security/
│   ├── PasswordManager.kt     # 密码管理
│   └── BiometricAuth.kt      # 生物识别（生命周期安全处理）
├── sync/
│   ├── WebDavManager.kt       # WebDAV 同步核心
│   └── SyncWorker.kt          # 后台同步任务
├── ui/
│   ├── MainActivity.kt        # Activity 入口
│   ├── AppNavigation.kt       # 导航图
│   ├── screens/               # 页面组件（账本/搜索/统计/储蓄/设置/订阅管理/锁屏/开屏）
│   ├── components/            # 公共 UI 组件
│   └── theme/                 # Material3 主题 + ThemeMode + LanguageMode
├── util/
│   ├── AppLogger.kt           # 文件日志
│   ├── LocaleHelper.kt        # 运行时语言切换
│   └── RecurringSchedule.kt   # 订阅周期日期计算
└── viewmodel/
    └── MainViewModel.kt       # 主 ViewModel
```

---

## 📄 许可证

本项目采用 **MIT + NO CLAUDE License (MITNC-1.0)**，全文见 [LICENSE](LICENSE)。

- 允许自由使用、修改、合并、发布、分发、再许可与销售；**Anthropic, PBC 及其关联方不在授权范围内**（详见 LICENSE 第 2 节）。
- 再分发或发布衍生作品时，须随附版权声明、许可声明与第 2 节全文。应用内 **设置 → 关于 → 开源许可** 可查看完整许可文本，`assets/LICENSE` 随 APK 一并分发。
- 第三方组件按其各自许可分发：SQLCipher for Android（Community Edition，BSD-style）、SQLite（公有领域）、OpenSSL（Apache-2.0 / OpenSSL 双许可）、AndroidX / Kotlin / OkHttp / Zip4j（Apache-2.0），声明见 [THIRD_PARTY_NOTICES.txt](app/src/main/assets/THIRD_PARTY_NOTICES.txt)。

---

*本项目为个人使用工具，不收集任何用户数据。*

# Android Scaffold

用于新项目起步的 Kotlin / Jetpack Compose 多模块脚手架。示例无真实后端、域名或账号，默认运行本地 Mock；它展示可替换的网络、缓存与页面闭环，而不是一个已接入服务端的产品。

## 特性

- `app → feature → core` 单向依赖，feature 之间通过导航参数或稳定接口解耦。
- `build-logic` 提供 Android application/library 及 Compose 组合插件；namespace 从模块路径推导。
- 插件、依赖、SDK 和应用版本唯一维护于 `gradle/libs.versions.toml`，使用 Gradle 8.13 Wrapper。
- 通用请求执行器：结果封装、解码、5 秒超时、最多三次幂等 GET 重试（200 → 400ms 退避），正确传播取消。
- ViewModel → Repository → 网络共用关联 ID；可用的 logcat 后端、字段白名单和脱敏测试。
- Home 示例演示远端 JSON → 仓库 → JSON 缓存 → ViewModel/Flow → Compose → 导航；可切换模拟离线，观察缓存提示与重试。
- Release 默认开启 R8/资源压缩，提供环境变量签名模板；Apache-2.0 全文许可、单测与 CI 配置。

## 技术基线与快速开始

固定 AGP 8.13.2、Kotlin 2.3.20、compileSdk/targetSdk 36、minSdk 26。安装 **JDK 17** 与 Android SDK Platform 36；Gradle 编译由 `jvmToolchain(17)` 固定到 JDK 17，不能只装 JDK 21 然后依赖默认 JVM target。Gradle 启动器可运行于 17/21，但构建机仍需可发现的 JDK 17。

在仓库根目录执行：

```bash
# 推荐设置 JAVA_HOME 指向已安装的 JDK 17。
# 未配置 ANDROID_HOME 时，创建本机文件；替换占位路径，该文件不会提交。
printf 'sdk.dir=/你的/Android/sdk\n' > local.properties
./gradlew assembleDebug testDebugUnitTest lint
```

产物：`app/build/outputs/apk/debug/app-debug.apk`。安装后先正常加载，再点击「演示离线加载」：可看到三次请求尝试与缓存提示；点击「恢复模拟网络」重新加载。调试日志用 `adb logcat -s Scaffold` 观察，按页面可复制的关联 ID 关联各层事件。首次加载前进入离线状态且没有缓存时显示本地错误文案，服务端原始消息不会直接上屏。

## 模块结构

```text
app/                         根依赖组装、NavHost、安全区、应用资源
build-logic/convention/      Android/Compose、namespace、JDK、Release 约定
core/common/                 关联 ID、SafeLog、AndroidLog、字段白名单
core/result/                 AppResult 成功/失败结果
core/network/                无业务的传输接口、请求执行/超时/重试/解码
core/datastore/              KeyValueStore 接口、线程安全内存实现
core/designsystem/           跟随系统深色的主题与 Surface
core/ui/                     通用异步状态组件
feature/home/
  data/                      Home DTO、Mock 传输、JSON 适配器、缓存与仓库
  domain/                    Home 模型、加载接口、离线回退元信息
  presentation/              ViewModel、状态机与 Compose 页面
docs/                        架构、新增模块、扩展说明及修复验证记录
.github/workflows/           本地提交的 GitHub Actions 构建配置
```

## 选型与替换

| 能力 | 首版选择与原因 | 替换入口 |
| --- | --- | --- |
| DI | 手写构造注入，依赖显式、无额外生成插件 | `app/ScaffoldApplication.kt` 的 AppContainer；可改 Hilt/Koin |
| 网络 | 业务无关 NetworkClient + NetworkExecutor，Mock 无需后端即可运行 | 实现 NetworkClient，注入执行器；业务 DTO 留在 feature |
| 序列化 | kotlinx.serialization JSON 树与显式适配器，无反射/生成要求 | feature/data 的 HomeItemJson，可换生成 serializer/Moshi |
| 本地存储 | Mutex 保护的内存 KeyValueStore，条目以 JSON 真正读写 | 实现 KeyValueStore 为 DataStore/Room；当前不跨进程持久化 |
| 导航 | Navigation Compose，app 集中注册、feature 不相互依赖 | 根 NavHost；可改类型安全 route |
| 图片 | 首版无图片依赖，避免未使用 SDK 进入 APK | 业务需要时加入 Coil，并隔离实现 |
| 日志 | SafeLog + AndroidLog，最终输出口显式字段白名单 | app 统一注入；Release 保留错误，不打印异常原始 message/cause |

**缓存边界：** 同一个 store 上重建数据源可以读回序列化条目；AppContainer 保留进程级 store，Activity 重建可复用。杀进程后内存数据丢失，真实 DataStore 尚未接入，不能把此示例视为持久化实现。回退数据带 `fromCache/errorCode/correlationId`，页面明确标注离线。

## 网络安全

已声明 `INTERNET` 权限，manifest 引用了只允许 HTTPS 的 `res/xml/network_security_config.xml`：

```xml
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
</network-security-config>
```

targetSdk 36 下明文 HTTP 默认不允许。若联调确需 HTTP，应在 debug 源集覆盖 `networkSecurityConfig`，仅为指定测试域配置 `domain-config`；不要全局放开或把开发例外带入 Release。详见 [扩展点说明](docs/扩展点说明.md)。

## Release 与测试

`./gradlew assembleRelease` 默认生成压缩后的 **unsigned APK**；不填假密钥、不自动使用 debug 签名。正式签名前同时设置：

```bash
export SCAFFOLD_KEYSTORE_PATH='/绝对路径/release.jks'
export SCAFFOLD_KEYSTORE_PASSWORD='通过安全的本机/CI密钥注入'
export SCAFFOLD_KEY_ALIAS='你的别名'
export SCAFFOLD_KEY_PASSWORD='通过安全的本机/CI密钥注入'
./gradlew assembleRelease
```

不要把密钥或上述真实值写入仓库。四项只填一部分会在配置阶段失败；实际签名与发布须由项目 owner 单独配置并验证。

单测覆盖 AppResult、日志字段过滤、并发 store、网络超时/重试/取消、仓库异常/缓存回退及 ViewModel 加载 → 错误 → 重试状态机。`assembleDebugAndroidTest` 可编译检查，但当前没有仪器测试源集/runner；它的成功不代表真机验收。CI 文件只配置上述三项检查，本轮未触发远端 CI。

## 设计来源

**借鉴思路：** CoolMallKotlin 的约定插件、按职责划分 core/feature、主题与通用组件、Repository/ViewModel 分层。未复制业务代码、资源、文案、包名、品牌或协议。

**自主设计：** 无业务品牌的包名；feature 自有业务 DTO；通用执行器与可取消的有界重试；从用户操作起贯穿的关联 ID；默认拒绝未知字段的日志白名单；带诊断元信息的离线回退；显式 JSON 适配器与手写组装根。这样可以保持 core 稳定，同时让示例在无后端的环境下实际运行、触发失败和验证扩展点。

新增模块按 [新增模块指南](docs/新增模块指南.md) 执行；架构边界见 [架构说明](docs/架构说明.md)，贡献规范见 [CONTRIBUTING](CONTRIBUTING.md)。

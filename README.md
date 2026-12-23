# Android Scaffold

用于新项目起步的 Kotlin / Jetpack Compose 多模块脚手架。内置可用的 OkHttp 网络客户端与 DataStore Preferences 磁盘存储，不内置真实后端、域名或账号。Debug 无配置时使用本地 Mock；Release 无配置时明确返回 NETWORK_NOT_CONFIGURED，绝不返回假数据。

## 特性

- `app → feature → core` 单向依赖，feature 之间通过导航参数或稳定接口解耦。
- `build-logic` 提供 Android application/library 及 Compose 组合插件；namespace 从模块路径推导。
- 插件、依赖、SDK 和应用版本唯一维护于 `gradle/libs.versions.toml`，使用 Gradle 8.13 Wrapper。
- 通用请求执行器：结果封装、解码、单次 5 秒/整体 8 秒预算、最多三次幂等 GET 重试、指数退避加 full jitter、429/5xx 遵守 Retry-After，正确传播取消。
- ViewModel → Repository → 网络共用关联 ID；可用的 logcat 后端、字段白名单和脱敏测试。
- Home 示例演示远端 JSON → 仓库 → JSON 缓存 → ViewModel/Flow → Compose → 导航；仅 Debug 可切换模拟离线，观察缓存提示与重试，缓存真实落盘。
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
app/src/main/                根依赖组装、NavHost、安全区、应用资源
app/src/debug/               Mock 传输、离线演示按钮及文案
app/src/release/             真实客户端或明确失败的未配置客户端
build-logic/convention/      Android/Compose、namespace、JDK、Release 约定
core/common/                 关联 ID、SafeLog、AndroidLog、字段白名单
core/result/                 AppResult 成功/失败结果
core/network/                OkHttp 传输、整体预算、Retry-After/重试/解码
core/datastore/              KeyValueStore 接口、DataStore 实现与错误桥接
core/designsystem/           跟随系统深色的主题与 Surface
core/ui/                     通用异步状态组件
feature/home/
  data/                      Home DTO、独立缓存 JSON schema、仓库
  domain/                    Home 模型、加载接口、离线回退元信息
  presentation/              ViewModel、状态机与 Compose 页面
docs/                        架构、新增模块、扩展说明及修复验证记录
.github/workflows/           本地提交的 GitHub Actions 构建配置
```

## 选型与替换

| 能力 | 首版选择与原因 | 替换入口 |
| --- | --- | --- |
| DI | 手写构造注入，依赖显式、无额外生成插件 | `app/ScaffoldApplication.kt` 的 AppContainer；可改 Hilt/Koin |
| 网络 | OkHttp 4.12 + NetworkExecutor，异步请求/取消成熟、可用本地服务器测试 | 配置 scaffoldBaseUrl 即可使用；也可实现 NetworkClient 换 Ktor，业务 DTO 留在 feature |
| 序列化 | kotlinx.serialization JSON 树与显式适配器，无反射/生成要求 | 远端 HomeItemJson 与独立 HomeCacheJson；可换生成 serializer/Moshi |
| 本地存储 | DataStore Preferences 1.2，原子落盘、Flow 读取、Mutex 串行读写 | AppContainer 默认已使用；可实现 KeyValueStore 换 Room，失败支持 readResult/writeResult |
| 导航 | Navigation Compose，app 集中注册、feature 不相互依赖 | 根 NavHost；可改类型安全 route |
| 图片 | 首版无图片依赖，避免未使用 SDK 进入 APK | 业务需要时加入 Coil，并隔离实现 |
| 日志 | SafeLog + AndroidLog，最终输出口显式字段白名单 | app 统一注入；Release 保留错误，不打印异常原始 message/cause；异常类名保留，其余栈帧需 mapping.txt + retrace |

**缓存边界：** 默认磁盘文件为 scaffold_debug/scaffold_release.preferences_pb，构建类型隔离，防止演示数据混入发布缓存。JSON 使用独立的 home.items.v1 本地 schema，不复用远端 DTO；测试已关闭并重建 DataStore 验证读回。回退数据保留 fromCache/errorCode/correlationId，损坏文件返回类型化错误，不静默清空。存储读写接收调用方透传的关联 ID 并写进 storage_completed 日志；已取消的加载不再落盘。错误态与缓存兜底态会把错误码显示在界面上。Android 进程恢复和真实设备文件系统仍需设备验收。

## 使用真实网络

在根目录构建时传入非敏感服务地址（必须替换占位符）：

```bash
./gradlew assembleDebug -PscaffoldBaseUrl='https://<服务主机>/api/'
./gradlew assembleRelease -PscaffoldBaseUrl='https://<服务主机>/api/'
```

地址写入 BuildConfig.API_BASE_URL，不用于存放账号、Token 或密钥。Home 示例相对路径 /home/items 会拼为 /api/home/items；真实业务应替换 feature 自有接口/DTO。Debug 配置真实地址后自动使用 OkHttp 并隐藏演示按钮；Release 不编译 Mock 类/按钮/文案，空地址使用 UnconfiguredNetworkClient 返回明确错误。构建命令本身不会调用服务。

请求头统一写入 X-Correlation-ID；NetworkResponse 支持读取 Retry-After 等响应头。OkHttp 显式设置 connect/read/write/call 超时并关闭内部重试和重定向，NetworkExecutor 统一控制总预算与重试。完整替换方式见 [扩展点说明](docs/扩展点说明.md)。

## 网络安全

已声明 `INTERNET` 权限，manifest 引用了只允许 HTTPS 的 `res/xml/network_security_config.xml`：

```xml
<network-security-config>
    <base-config cleartextTrafficPermitted="false" />
</network-security-config>
```

targetSdk 36 下明文 HTTP 默认不允许。真实地址默认仅接受 HTTPS。JVM 本地测试用 allowLocalHttp=true 仅放行 loopback；Android 若需 loopback HTTP 联调，还须在 debug 注入显式开启该参数并覆盖 networkSecurityConfig 的限定域配置，不得带入 Release。详见 [扩展点说明](docs/扩展点说明.md)。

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

**Release 排障：** Release 产物保留 SourceFile/LineNumberTable 与异常类名（`-keepnames class * extends java.lang.Throwable`），`adb logcat -s Scaffold` 里的 failureReason 与异常类型仍是原始类名；其余业务类的栈帧是混淆名，需要用 `app/build/outputs/mapping/release/mapping.txt` 配合 retrace 还原后再定位代码。请保留每次发布对应的 mapping.txt，否则只能按混淆符号和行号硬猜。

单测包含原有 AppResult/过滤/仓库/ViewModel 状态机回归，以及真实 OkHttp 对本地 MockWebServer 的成功、非 2xx、超时、429 Retry-After、重试、取消与解码失败；DataStore 测试覆盖真实文件重建读取、损坏和并发写，不访问外部服务。`assembleDebugAndroidTest` 可编译检查，但当前没有仪器测试源集/runner；它的成功不代表真机验收。CI 同时配置 Debug/Release 构建、单测、lint 和 Release APK 演示标识扫描，本轮未触发远端 CI。

## 设计来源

**借鉴思路：** CoolMallKotlin 的约定插件、按职责划分 core/feature、主题与通用组件、Repository/ViewModel 分层。未复制业务代码、资源、文案、包名、品牌或协议。

**自主设计：** 无业务品牌的包名；feature 自有业务 DTO；通用执行器与可取消的有界重试；从用户操作起贯穿的关联 ID；默认拒绝未知字段的日志白名单；带诊断元信息的离线回退；显式 JSON 适配器与手写组装根。这样可以保持 core 稳定，同时让示例在无后端的环境下实际运行、触发失败和验证扩展点。

新增模块按 [新增模块指南](docs/新增模块指南.md) 执行；架构边界见 [架构说明](docs/架构说明.md)，贡献规范见 [CONTRIBUTING](CONTRIBUTING.md)。

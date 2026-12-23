# Android Scaffold

一个可直接复制起步的开源 Android 项目脚手架。它提供 Kotlin、Jetpack Compose、协程/Flow、Gradle Kotlin DSL、Version Catalog 和可替换的数据边界，让新项目优先编写业务规则，而不是重复搭建基础设施。

## 特性

- `app` 壳、`core` 基础能力、`feature` 业务模块三层结构，feature 之间不互相依赖。
- `build-logic` 约定插件统一 Android/Kotlin/Compose 配置，版本集中在 `gradle/libs.versions.toml`。
- `AppResult` 统一成功/失败结果；网络请求携带 `correlationId`，日志白名单过滤 Token、密钥和密码字段。
- Home 示例完整演示远端数据 -> 本地缓存 -> Repository -> ViewModel -> Compose -> Navigation。
- 手写构造注入便于理解和替换；可按规模接入 Hilt/Koin。
- Apache-2.0 License，适合二次开源和商业项目。

## 技术基线

AGP 8.13.2、Kotlin 2.3.20、JDK 17（本机使用 JDK 21 也可构建）、compileSdk/targetSdk 36、minSdk 26。Compose BOM、Lifecycle、Navigation、DataStore、协程版本统一由 version catalog 管理。

## 快速开始

```bash
# Android SDK 路径未被环境变量发现时，创建本地文件（该文件已被 gitignore）
printf 'sdk.dir=/你的/Android/sdk\n' > local.properties
./gradlew assembleDebug
./gradlew testDebugUnitTest
./gradlew lint
```

`app/build/outputs/apk/debug/app-debug.apk` 是可安装的调试包。示例页使用本地 Mock，不需要域名、账号或密钥；接入真实服务时实现 `core:network` 的 `NetworkClient` 接口。

## 目录结构

```text
app/                         应用壳、根依赖组装、Navigation 注册
build-logic/convention/      Android application/library 约定插件
core/common/                 关联 ID、日志接口与敏感字段过滤
core/result/                 AppResult 结果封装
core/network/                网络边界、Mock 客户端、远端 DTO
core/datastore/              本地键值存储边界与内存实现
core/designsystem/           Compose 主题和基础 Surface
core/ui/                     可复用加载/错误组件
feature/home/                示例 feature：data/domain/presentation 分层
docs/                        架构、新增模块和扩展点说明
```

## 新增 Feature

完整步骤见 [`docs/新增模块指南.md`](docs/新增模块指南.md)。核心流程是：在 `settings.gradle.kts` include 新模块；使用 `com.example.scaffold.android.library`；只依赖需要的 core；按 `data/domain/presentation` 分层；在 app 注册导航路由和根依赖；补充单测后运行构建与 lint。Feature 之间通过 Navigation 参数或 core 中的稳定接口通信，禁止直接互相依赖。

## 设计来源和重新设计

借鉴 CoolMallKotlin 的思路：用约定插件减少模块重复配置；按 core 能力和 feature 业务拆分；Compose 主题、通用 UI、ViewModel 分层和 Repository 边界集中复用。这些只是结构经验，未复制其业务代码、资源、包名、文案、接口协议或品牌。

本脚手架重新设计了无业务品牌的 `com.example.scaffold` 包名；使用 `AppResult` + `correlationId` 统一错误和诊断链路；用 `NetworkClient`、`KeyValueStore` 接口配合可运行 Mock 让首次启动无需后端；默认采用手写构造注入，避免新项目被 DI 框架锁定；只让 Compose 模块启用 Compose 编译器，保持纯 Kotlin core 模块轻量。

## 选型与替换

- 网络：当前是 `NetworkClient` 接口和 `MockNetworkClient`，真实项目可在 `core:network` 内实现 Retrofit/OkHttp 或 Ktor，Repository 不变。
- 本地存储：当前用 `KeyValueStore` 和内存实现保证示例可重复；可实现 DataStore Preferences 或 Room，feature 只依赖接口。
- DI：当前由 `MainActivity` 的 `ViewModelFactory` 手动组装，模块边界明确后可换成 Hilt/Koin。
- 图片：首版没有业务图片依赖；需要时在独立 core/image 或 feature 内加入 Coil，并保持模型只暴露 URL。
- 导航：使用 Navigation Compose 字符串 route；大型应用可集中定义 typed route 或替换为其他导航方案。

## 贡献

请先阅读 [`CONTRIBUTING.md`](CONTRIBUTING.md)，保持中文注释与关键链路日志，新增模块需补文档和测试。提交前执行 `assembleDebug`、`testDebugUnitTest` 和可运行时的 `lint`。

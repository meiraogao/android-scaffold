# 贡献指南

1. 从主分支创建分支，保持提交小而聚焦；按项目 owner 授权决定合并与发布。
2. 新增/修改核心逻辑时同步维护中文注释、关键链路日志和必要单测。使用 SafeLog；字段和值均不得含 Token、密钥、密码、原始服务端响应或不必要个人信息。
3. 新增 feature 遵循 docs/新增模块指南.md，feature 不直接互相依赖，core 不承载具体业务 DTO。
4. 提交前运行 `./gradlew assembleDebug testDebugUnitTest lint`，记录实际结果；需要时验证 Release 和设备。NO-SOURCE、Mock 测试与真实网络/持久化/真机证据必须分别描述。
5. 不提交 local.properties、build 产物、keystore 或密钥；签名通过环境变量注入。
6. Java/Kotlin 编译使用 JDK 17 toolchain；修改版本只编辑根 catalog，不在 build-logic 中双写版本。

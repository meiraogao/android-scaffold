# 贡献指南

1. 从主分支创建分支，保持提交小而聚焦。
2. 新增或修改核心逻辑时补充中文注释、关键链路日志和必要单测；日志不得包含 Token、密钥、密码或不必要个人信息。
3. 新增 feature 遵循 `docs/新增模块指南.md`，禁止 feature 互相直接依赖。
4. 提交前运行 `./gradlew assembleDebug testDebugUnitTest lint`，在描述中记录命令结果。
5. 仅提交源代码、文档和配置，不提交 `local.properties`、build 产物或密钥。

# 协作约定

- **云端/本地混用规范**：云端修改默认切新分支提交并确保 GitHub Actions CI（单元测试 + Debug 构建）通过；本地与云端混用前先执行 `git pull` / `git fetch` 同步最新分支。
- **双风味验证命令**（本项目含 `cn` / `global` 两个 productFlavor）：
  - 单元测试：`./gradlew testCnDebugUnitTest testGlobalDebugUnitTest --stacktrace`
  - Debug 打包：`./gradlew assembleCnDebug assembleGlobalDebug --stacktrace`

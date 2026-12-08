# 环境与部署验收

当前为部署方案，已核对 RuoYi Vue Pro 源码结构和本地构建配置。生产配置和恢复演练待正式验收。

| 环境 | 预备和验证步骤 |
| --- | --- |
| 本地开发 | 核对源码、构建工具、锁文件、JDK 和 Node。复制环境配置样例到受忽略的本地配置，从隔离测试库应用基线及增量迁移，连接独立 Redis 数据空间。指定私有文件目录和日志目录，启动后端和前端，验证健康、登录、动态菜单及一条真实业务读链路。 |
| 测试 | 使用独立数据库、专用非生产账号与模拟个人信息的测试夹具。运行空库初始化、增量升级、启动、权限专项、浏览器回归、并发测试和备份恢复。记录版本、迁移号、用例及复现实验配置。 |
| 生产 | 审核变更、迁移、容量、密钥、域名和维护窗口。预先受控备份，逐项部署、验证、监控和保留回滚点。生产实际操作需明确授权。 |

## 本地基线复现

1. 在 `ruoyi-vue-pro-master` 下使用 JDK 8 执行 `mvn -B -ntp package`，依次编译、运行测试并构建 `yudao-server/target/yudao-server.jar`。本轮使用 IDE 自带 Maven 3.9.16。
2. 在专用 MySQL 测试实例导入 `sql/mysql/ruoyi-vue-pro.sql` 与 `sql/mysql/quartz.sql`。后端启动时覆盖 `spring.datasource.dynamic.datasource.master`、`spring.datasource.dynamic.datasource.slave` 和 `spring.redis` 的连接参数。两套依赖监听回环地址，后端默认本地端口 48080。测试时关闭 `yudao.security.mock-enable`，使用测试账号真实登录，停用本地计划任务自动启动。
3. 在工作区根目录执行 `scripts/prepare-baseline-ui.ps1 -Destination <新目录>`。在该目录用 Node 22.22.1 与 pnpm 10.28.0 执行 `pnpm install --frozen-lockfile`、`pnpm run build:local`。构建使用 `.env.local`，其本地 API 地址默认 `http://localhost:48080/admin-api`。预览可运行 `pnpm exec vite preview --host 127.0.0.1 --port 15173 --strictPort --mode env.local`。归档里的 MES 文件保留原处，直接覆盖会导致版本不匹配。
4. 从工作区运行 `scripts/test-baseline-api.ps1`，传入隔离后端地址、租户 ID 与测试账号 `PSCredential`。浏览器脚本使用 `playwright` 及本机 Edge，设置 `EDU_TEST_UI_URL`、`EDU_TEST_USER`、`EDU_TEST_PASSWORD`、`EDU_TEST_TENANT` 后运行 `node scripts/test-baseline-browser.cjs`。还可加 `--login-screen-only` 单独验证前端路由守卫和登录页面。环境变量只注入测试进程，凭据不写入版本文件。

## 本机教学平台

工作区 `frontend/` 为正式前端。使用锁文件安装依赖，在构建进程将 `VITE_APP_DEFAULT_LOGIN_PASSWORD` 设为空，再执行 `pnpm run build:local`。后端使用 JDK 8 完成 `mvn -B -ntp package`。

运行 `py -3 -B scripts/local-education.py --mode local --java <JDK8 的 java.exe> --node <Node22 的 node.exe>`。实例目录默认为 `C:/Temp/yudao-education-local`，包含私有日志、数据库和凭据。首次以进程环境变量 `EDU_DEPLOY_SEED_PASSWORD` 提供基线管理员凭据，脚本通过现有个人中心接口轮换并将新凭据写入受 ACL 限制的 `local-admin.txt`。浏览器入口为 `http://127.0.0.1:15173`，服务端为 `127.0.0.1:48080`。

专用 MySQL 监听 `33326`，Redis 监听 `36399`，都仅绑定回环地址。验证使用 `edu_verify` 和 Redis DB 1，本机使用库为 `edu_local` 和 Redis DB 0。基线 SQL 仅导入新库，V001–V008 可串行重跑。使用 `--mode stop-app` 停止应用后端，再用 `--mode local` 重启，数据保存在原实例。前端预览和依赖服务可在切换验证与部署库时复用。

首次启动时，如主文件存储仍为初始七牛示例且随附数据库存储已配置回环地址，启动脚本通过原生文件配置接口启用数据库存储。原示例配置及已设置的自定义主存储均予以保留。

本次在 Windows 上实际启动了上述四个回环监听端口，并使用轮换后的新管理员凭据通过部署后浏览器验证。启动日志和数据位于实例目录。

Nginx 方案为 HTTPS 入口、实际静态产物目录、按已核对的 API 前缀代理。确认应用支持时使用 SPA 路由回退，保留正确的 Host 和代理传输头。分别配置上传限制、请求超时、流式下载及健康检查。私有教学文件统一走鉴权接口。HTTP 重定向至 HTTPS，证书及更新流程由部署环境托管。

Docker Compose 方案沿用实测镜像及配置，以代理、应用、数据库和 Redis 为候选服务。内网隔离数据库和 Redis，挂载持久数据库、私有文件及必要目录，注入环境密钥并设置健康检查。是否使用 Compose 依部署条件决定。

备份同时记录数据库、私有教学文件、迁移版本和可恢复时间点，保存在权限受控的独立位置。恢复先在隔离环境验证初始化版本、校验和、关键表计数、账户登录、文件引用和成绩。配置结构化日志与轮转，监控错误、慢查询、缓存、存储和任务滞后。备份周期与 RPO/RTO 由目标学校环境确认。

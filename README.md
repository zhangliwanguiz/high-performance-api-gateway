# 基于 Netty 实现的高性能 API 网关

一个基于 **Netty + Nacos + Redis + Hystrix** 的自研 HTTP API 网关，支持动态路由、负载均衡、灰度发布、JWT 鉴权、限流、熔断降级、接口 Mock 与监控指标暴露。全部规则通过 Nacos 配置中心**热更新**，无需重启网关。

> 架构与关键实现细节见 [docs/技术设计说明.md](docs/技术设计说明.md)。

---

## 一、整体架构

```
客户端请求
   │
   ▼
Netty 服务端 (默认端口 5555)
   │  HttpServerCodec → HttpObjectAggregator → NettyHttpServerHandler
   ▼
NettyCoreProcessor（可选经 Disruptor 无锁队列异步化）
   │  解析请求头 uniqueId → 定位服务定义 → 匹配路由规则 → 构建 GatewayContext
   ▼
过滤器责任链（SPI 加载，按 order 排序，Caffeine 缓存过滤器链）
   │  灰度(0) → 监控开始(-1) → Mock(0) → 鉴权(1) → 限流(50)
   │  → 负载均衡(100) → 路由转发(MAX) → 监控结束(MAX)
   ▼
AsyncHttpClient 异步转发到后端实例（Nacos 服务发现）
   │
   ▼
响应写回客户端 + 访问日志 + Prometheus 指标 (端口 18000)
```

**核心约定**：客户端请求必须携带请求头 `uniqueId`（格式 `服务ID:版本`，如 `backend-http-server:1.0.0`），网关据此定位后端服务；未携带时返回 400。

## 二、模块说明

| 模块 | 说明 |
| --- | --- |
| `gateway-core` | 网关核心：Netty 服务端/客户端、过滤器链、启动类 `org.zlw.core.Bootstrap` |
| `gateway-common` | 公共模型：Rule/ServiceDefinition/ServiceInstance、动态配置管理器、异常与常量 |
| `gateway-client` | 后端接入 SDK：`@ApiService`/`@ApiInvoker` 注解自动扫描并注册到 Nacos |
| `gateway-config-center` | 配置中心抽象 + Nacos 实现（规则热更新监听） |
| `gateway-register-center` | 注册中心抽象 + Nacos 实现（服务注册、订阅、摘除） |
| `backend-http-server` | 示例后端：提供 `/http-server/ping`（返回实例端口，便于观察负载均衡） |
| `backend-jwt_server` | 示例用户服务：`/user/login` 签发 JWT，`/user/private/user-info` 需鉴权 |
| `config/` | Nacos 规则基线配置 `api-gateway-rules.json`（可直接导入） |

## 三、环境要求与快速开始

### 3.1 环境要求

| 组件 | 版本要求 | 说明 |
| --- | --- | --- |
| JDK | 17+ | 编译与运行 |
| Maven | 3.8+ | 构建（建议配置阿里云镜像） |
| Nacos Server | 2.x | 单机模式即可，地址 `127.0.0.1:8848` |
| Redis | 任意稳定版 | 仅分布式限流需要，地址 `127.0.0.1:6379` |

### 3.2 启动顺序

依次启动 **Nacos → Redis → 后端服务 → 网关**；JDK、Maven、Nacos、Redis 按常规方式安装或解压即可，无特殊路径依赖。也可自行封装 `start-all` / `stop-all` 脚本批处理上述命令。

### 3.3 手动启动步骤

```bash
# 1. 构建全部模块
mvn -Dmaven.test.skip=true install

# 2. 启动 Nacos（单机）与 Redis

# 3. 启动后端服务（可多实例，端口由 --server.port 指定）
java -jar backend-http-server/target/backend-http-server-1.0-SNAPSHOT.jar --server.port=8083 --api.gray=false
java -jar backend-http-server/target/backend-http-server-1.0-SNAPSHOT.jar --server.port=8084 --api.gray=false
java -jar backend-http-server/target/backend-http-server-1.0-SNAPSHOT.jar --server.port=8085 --api.gray=true
java -jar backend-jwt_server/target/backend-jwt_server-1.0-SNAPSHOT.jar

# 4. 启动网关
java -cp "gateway-core/target/classes;<依赖目录>/*" org.zlw.core.Bootstrap
```

> 依赖目录可用 `mvn -pl gateway-core dependency:copy-dependencies -DoutputDirectory=lib` 生成。
> 注意：`async-http-client 2.0.37` 的传递 Netty 4.0 已在根 POM 中排除，务必使用修复后的 POM 构建，否则会出现 `NoSuchMethodError`。

### 3.4 导入网关规则

将 `config/api-gateway-rules.json` 的内容发布到 Nacos：**dataId = `api-gateway`，group = `dev`，type = JSON**。

方式一：Nacos 控制台（`http://127.0.0.1:8848/nacos`）手工创建；
方式二：命令行发布：

```bash
curl -X POST "http://127.0.0.1:8848/nacos/v1/cs/configs" \
  --data-urlencode "dataId=api-gateway" \
  --data-urlencode "group=dev" \
  --data-urlencode "type=json" \
  --data-urlencode "content@config/api-gateway-rules.json"
```

规则修改后网关**自动生效**（配置中心监听热更新，约 1~2 秒）。

## 四、功能验证手册（复制即用）

以下命令均假设网关运行在 `127.0.0.1:5555`。

### 4.1 路由转发 + 负载均衡（轮询）

```bash
# 连续执行 3 次，返回值中的端口会在 8083/8084/8085 间轮转
curl -H "uniqueId: backend-http-server:1.0.0" http://127.0.0.1:5555/http-server/ping
# 预期：pong from port 8083 / 8084 / 8085
```

### 4.2 灰度发布

```bash
# 灰度请求只路由到 gray=true 的实例（当前为 8085）
curl -H "uniqueId: backend-http-server:1.0.0" -H "gray: true" http://127.0.0.1:5555/http-server/ping
# 预期：始终返回 pong from port 8085
```

### 4.3 接口 Mock

```bash
curl -H "uniqueId: backend-http-server:1.0.0" http://127.0.0.1:5555/http-server/mock
# 预期：{"status":200,"code":0,"data":{"code":0,"msg":"mock data from gateway"}}（网关直接返回，不经过后端）
```

### 4.4 JWT 鉴权

```bash
# 登录获取 JWT（写入 Cookie user-jwt）
curl -i -c cookies.txt -X POST "http://127.0.0.1:5555/user/login?phoneNumber=13800000000&code=1234" \
     -H "uniqueId: backend-user-server:1.0.0"

# 携带 Cookie 访问私有接口（user_auth_filter 已启用）
curl -i -b cookies.txt -H "uniqueId: backend-user-server:1.0.0" http://127.0.0.1:5555/user/private/user-info

# 不带 Cookie 访问 → 401 {"status":401,"code":401,"message":"用户未登陆"}
curl -i -H "uniqueId: backend-user-server:1.0.0" http://127.0.0.1:5555/user/private/user-info
```

### 4.5 限流（热更新演示）

在 Nacos 中把 `http-server-rule` 的 `flowCtlConfigs` 改为（保存即生效）：

```json
"flowCtlConfigs": [
  {"type": "path", "value": "/http-server/ping", "model": "distributed",
   "config": "{\"duration\":10,\"permits\":3}"}
]
```

- `model: distributed`：Redis 固定窗口，10 秒内第 4 次起返回 **429** `您的请求过于频繁,请稍后重试`；窗口过期自动恢复。
- `model: Singleton`：单机 Guava 令牌桶限流，无需 Redis。
- Redis 故障时限流自动放行（fail-open），不影响正常转发。

### 4.6 熔断降级（热更新演示）

在 Nacos 中把 `http-server-rule` 的 `hystrixConfigs` 改为：

```json
"hystrixConfigs": [
  {"path": "/http-server/ping", "timeoutInMilliseconds": 1000,
   "threadCoreSize": 10, "fallbackResponse": "服务暂时不可用，请稍后重试。"}
]
```

把 `timeoutInMilliseconds` 调小（如 1）即可看到降级响应；配置了熔断的路径不再执行重试，由 Hystrix 全权负责。

### 4.7 监控指标（Prometheus）

```bash
curl http://127.0.0.1:18000/prometheus
# 输出 gateway_request 计时指标（按 uniqueId/protocol/path 打标）
```

### 4.8 访问日志

每次请求完成后写入 `gateway-core 运行目录/logs/access.log`，字段依次为：
`耗时(ms) 客户端IP uniqueId HTTP方法 路径 状态码 响应大小`。

## 五、配置参考

### 5.1 规则字段（Nacos `api-gateway` 配置，JSON）

| 字段 | 说明 |
| --- | --- |
| `rules[].id / name` | 规则唯一标识与名称 |
| `rules[].protocol` | 协议，当前支持 `http` |
| `rules[].serviceId` | 目标服务 ID（与后端 `@ApiService(serviceId=...)` 一致） |
| `rules[].prefix / paths` | 匹配前缀与路径；先按 `服务ID.路径` 精确匹配，再按前缀匹配 |
| `rules[].order` | 同一前缀多条规则时的优先级 |
| `rules[].filterConfigs` | 启用的过滤器：`load_balance_filter`（config 含 `load_balance: RoundRobin/Random`）、`flow_ctl_filter`、`user_auth_filter`、`mock_filter` |
| `rules[].retryConfig.times` | 超时/IO 异常时的重试次数（0 为不重试） |
| `rules[].flowCtlConfigs[]` | 限流：`type=path`、`value=路径`、`model=distributed/Singleton`、`config={"duration":秒,"permits":次数}` |
| `rules[].hystrixConfigs[]` | 熔断：`path`、`timeoutInMilliseconds`、`threadCoreSize`、`fallbackResponse` |

### 5.2 运行时配置

| 文件 | 关键项 | 说明 |
| --- | --- | --- |
| `gateway-core/src/main/resources/gateway.properties` | `port`、`redis.*`、`jwtSecret` | 网关监听端口、Redis 连接池、JWT 签名密钥（可由环境变量 `JWT_SECRET` 覆盖） |
| `backend-*/src/main/resources/application.properties` | `server.port`、`api.registerAddress`、`api.env`、`api.gray`、`jwt.secret` | 后端端口、Nacos 地址、环境、是否灰度实例、JWT 签名密钥（可由环境变量 `JWT_SECRET` 覆盖） |
| `gateway-core/src/main/resources/log4j2.xml` | — | 控制台/滚动文件/访问日志三路输出 |

> 安全提示：仓库内的 `jwtSecret` 仅为本地演示默认值，部署时应通过环境变量 `JWT_SECRET` 注入独立密钥，且网关与用户服务保持一致。

## 六、工程优化与缺陷修复记录

| # | 问题 | 修复 |
| --- | --- | --- |
| 1 | 两个 `nacos-impl` 模块父 POM `relativePath` 指向错误，Maven 无法解析父 POM | 改为 `../pom.xml` |
| 2 | 新版 maven-compiler-plugin 默认关闭注解处理，Lombok 失效 | 根 POM 增加 `<proc>full</proc>` |
| 3 | `IGateWayRequest.java` 文件名与接口名大小写不一致，Windows 下编译失败 | 重命名为 `IGatewayRequest.java` |
| 4 | `async-http-client 2.0.37` 传递 Netty 4.0.52 与 `netty-all 4.1.51` 冲突，启动报 `NoSuchMethodError` | 根 POM 排除旧版 Netty |
| 5 | `ResponseHelper.getHttpResponse(ResponseCode)` 硬编码 500，鉴权失败/未匹配路径均返回 500 | 按各 `ResponseCode` 返回真实状态码（401/404/429…） |
| 6 | `UserAuthFilter` 无 Cookie 时 `getCookie(...).value()` 空指针 | 判空后抛 401 |
| 7 | `GatewayRequest.getCookie` 把所有 Cookie 存到同一 key，多 Cookie 场景错乱 | 按 Cookie 自身名称存取，且兼容无 Cookie 头 |
| 8 | `Rule.equals/hashCode` 误将对象强转 `FilterConfig`，Rule 集合操作抛 `ClassCastException`；`compareTo` 对 null order NPE | 按规则 id 比较，order 判空 |
| 9 | `NacosRegisterCenter.deregister` 误调 `registerInstance`，实例永远无法下线 | 改为 `deregisterInstance` |
| 10 | 注册中心定时订阅任务/事件回调抛异常导致调度终止 | 统一捕获并记录日志 |
| 11 | 重试逻辑被注释且在释放请求后执行（重试必失败） | 恢复重试，先判重试再释放资源；超时/IO 异常按 `retryConfig.times` 重试 |
| 12 | 访问日志被注释 | 启用 `accessLog` Logger，独立输出 `logs/access.log` |
| 13 | 限流拒绝抛普通 `RuntimeException` 返回 500 | 新增 `FLOW_CTL_LIMITED(429)`，返回正确语义 |
| 14 | `LoadBalanceFilter` 在判空前解引用实例且打印用 `System.out`；未配置负载均衡策略时 NPE | 判空后置、改用日志、无配置时快速失败 |
| 15 | Redis 工具类 `scriptLoad` 在判空前调用、锁逻辑错误、异常 `printStackTrace` | 重写 `JedisUtil/JedisPoolUtil`：判空、正确的单次初始化锁、异常入日志、Redis 故障时 fail-open |
| 16 | `MonitorEndFilter`（收尾计时）在稳定排序中先于 `RouterFilter` 执行 | 调整链路构建顺序：先路由转发、后监控收尾 |
| 17 | `NettyHttpServer` 绑定失败吞掉异常原因；`Bootstrap`/`NettyCoreProcessor` 遗留 `System.out` 与调试注释 | 统一改为日志并保留异常链 |
| 18 | 示例 `/ping` 返回 `pong——gray` 与灰度无关，且无法区分实例 | 返回 `pong from port {port}`；配置文件清理为可读注释版 |
| 19 | 缺少忽略规则，构建产物与运行日志易被误提交 | 补齐 `.gitignore`，忽略 `logs/`、`*.log`、`.idea/`、`target/` 等目录 |

## 七、已知限制

- 仅支持 HTTP 协议转发；Dubbo 相关枚举/常量为预留，未实现。
- 灰度判断包含“客户端 IP 哈希取模 1024 == 1”的固定放量逻辑（约 1/1024 客户端自动进灰度）。
- Hystrix 已停止演进，生产环境建议替换为 Sentinel/Resilience4j。
- 测试代码缺少 JUnit 用例，构建时请使用 `-Dmaven.test.skip=true`。
- `gateway-client` 的注册以启动时注解扫描为准，运行期新增接口需重启后端实例。

## 八、常见问题

| 现象 | 原因与处理 |
| --- | --- |
| 网关返回 400 “header中必须存在uniqueId参数” | 请求缺少 `uniqueId` 头，格式为 `服务ID:版本` |
| 网关返回 404 “未找到对应的服务定义” | 该 `uniqueId` 的后端未启动或未注册；检查 Nacos 控制台服务列表 |
| 网关启动报 `NoSuchMethodError: DefaultChannelId` | 使用了旧 POM 构建的依赖；重新 `mvn install` 后刷新 classpath |
| 限流不生效 | 确认 Redis 已启动、规则 JSON 的 `config` 是**字符串化的 JSON**（含转义） |
| 修改 Nacos 规则不生效 | 确认 dataId=`api-gateway`、group=`dev`；监听延迟约 1~2 秒 |

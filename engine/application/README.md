# Orcheng 发行版启动说明

`application` 模块将引擎装配为可独立运行的发行版：**同一个入口（`com.anyilanxin.Application`）支持单独启动 broker、单独启动 gateway、broker + gateway 一起启动三种形态**，可产出 fat jar、带启动脚本的分发包以及 Docker 镜像。

## 环境要求

- JDK 26
- 构建依赖私仓凭据（环境变量 `ALIYUN_REPO_USERNAME` / `ALIYUN_REPO_PASSWORD` 等，见 `buildSrc/common-config.gradle`）

## 构建产物

```bash
# 可执行 fat jar：engine/application/build/libs/orcheng-<version>.jar
./gradlew :engine:application:bootJar

# 分发目录/压缩包（bin/orcheng 启动脚本 + lib + config），当前版本 2026.11.1-alpha1
./gradlew :engine:application:installDist
./gradlew :engine:application:distZip

# Docker 镜像（jib，本地镜像 orcheng:<version>）
./gradlew :engine:application:jibDockerBuild

# Docker 镜像 tar 离线构建（基础镜像取自本地 tar，构建不访问镜像仓库、不需要 docker）
#   先导出基础镜像：docker save <基础镜像> -o base-jre.tar（基础镜像见 buildSrc/common-config.gradle）
./gradlew :engine:application:jibBuildLocalTar -PbaseImageTar=/path/to/base-jre.tar
#   产物 engine/application/build/jib-image.tar，导入：docker load -i engine/application/build/jib-image.tar
```

## 必需 JVM 参数

由于 agrona 限制，必须添加以下两条（`--add-opens` 按"模块/包"粒度生效，一条只开一个包，互不涵盖）：

```text
--add-opens=java.base/jdk.internal.misc=ALL-UNNAMED
--add-opens=java.base/java.util.zip=ALL-UNNAMED
```

- `jdk.internal.misc`：agrona `UnsafeBuffer` 等基础能力所需；
- `java.util.zip`：agrona `Crc32c` 反射调用 JDK `CRC32C` 私有内建方法（journal 校验和热路径）所需，缺失时启动即抛 `InaccessibleObjectException`。

分发包 `bin/orcheng` 脚本与 jib 镜像已内置这两条参数；直接 `java -jar` 启动 fat jar 时必须手动加上，否则启动失败。

## 启动形态

同一个发行包支持三种启动形态，由 `start.type` 与内嵌 gateway 开关（`orcheng.broker.gateway.enable`，默认 `true`）决定：

| 形态 | 启动方式 | 说明 |
|------|----------|------|
| broker + gateway 一起启动（默认） | 不设 `start.type` 或 `-Dstart.type=broker` | 单进程，broker 内嵌 gateway，同时提供引擎能力与 gRPC 客户端接入 |
| 单独启动 broker | `-Dstart.type=broker -Dorcheng.broker.gateway.enable=false` | 关闭内嵌 gateway，纯引擎/存储节点，客户端接入走独立 gateway |
| 单独启动 gateway | `-Dstart.type=gateway` | 独立接入层进程，加入已有 broker 集群，转发客户端请求 |

`start.type` 三种指定方式按 Spring 优先级取值（命令行参数 > 系统属性 > 环境变量）：

```bash
java ... --start.type=gateway -jar orcheng-<version>.jar   # 命令行参数
java -Dstart.type=gateway ... -jar orcheng-<version>.jar   # 系统属性
START_TYPE=gateway java ... -jar orcheng-<version>.jar     # 环境变量
```

### 1. broker + gateway 一起启动（默认形态）

```bash
java --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED -jar orcheng-<version>.jar
```

内嵌 gateway 默认开启，gRPC 监听端口随 `start-port − port-offset` 自动推导（默认 24108，显式配置 `orcheng.broker.gateway.network.port` 优先；内嵌网关整套配置在 `orcheng.broker.gateway.*`，与独立网关的 `orcheng.gateway.*` 互不影响）。

### 2. 单独启动 broker

```bash
java -Dstart.type=broker -Dorcheng.broker.gateway.enable=false \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar
```

关闭内嵌 gateway 后不再监听 gRPC 端口（默认 24108），客户端需通过独立 gateway 接入。

### 3. 单独启动 gateway

需要已有 broker 集群；gateway 复用 `orcheng.cluster.*` 配置（node-id、seed-nodes、start-port）加入集群。与 broker 同机部署时错开 `start-port` 即可，gRPC 端口随 `start-port − port-offset` 自动推导：

```bash
java -Dstart.type=gateway \
  -Dserver.port=2025 -Dmanagement.server.port=9601 \
  -Dorcheng.cluster.node-id=gateway01 \
  -Dorcheng.cluster.start-port=24219 \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar
```

上例 gateway 的 gRPC 端口推导为 24218（24219 − 1），membership 端口 24219；如需固定 gRPC 端口，显式配置 `orcheng.gateway.network.port`。默认 seed `127.0.0.1:24109` 指向 broker node01 的 membership 端口。

## 默认端口与运行时目录

默认形态（broker + 内嵌 gateway）单机单节点启动后的监听端口：

| 端口 | 用途 | 协议 |
|------|------|------|
| 2024 | HTTP（REST / OpenAPI） | HTTP（TCP） |
| 9600 | Actuator（健康检查、指标、Prometheus） | HTTP（TCP） |
| 24108 | gRPC 客户端接入（broker 内嵌 gateway 或独立 gateway） | gRPC（HTTP/2，TCP） |
| 24109 | 集群 membership（`cluster.start-port` 锚点端口） | Aeron（可靠 UDP） |
| 24110 | broker 业务（raft）通信（`broker.network`，默认 start-port + port-offset） | Aeron（可靠 UDP） |

引擎端口以 `orcheng.cluster.start-port`（默认 24109）为锚点、`orcheng.cluster.port-offset`（默认 1，须 ≥ 1）为偏移量推导：gRPC = start-port − port-offset、membership = start-port、业务 = start-port + port-offset；任一平面显式配置了 `port` 则该平面不再推导。

- 数据目录：基于 `basedir`（默认当前目录）；
- 日志文件：`orcheng-<启动类型>.log`；
- 默认激活 `standalone` profile；dev/test profile 下数据写入临时目录并在停机时删除。

## 本机多节点 demo（4 节点）

node01 的 membership 端口为 24109，与默认 seed（`127.0.0.1:24109`）一致，其余节点保持默认 seed 即可加入集群。每节点只需设置 `node-id`、`start-port` 与 HTTP/actuator 端口，gRPC 与业务端口自动推导：

| 节点 | node-id | start-port | gRPC（−1） | membership | 业务（+1） | HTTP | actuator |
|------|---------|-----------|-----------|------------|-----------|------|----------|
| node01 | node01（默认） | 24109（默认） | 24108 | 24109 | 24110 | 2024（默认） | 9600（默认） |
| node02 | node02 | 24119 | 24118 | 24119 | 24120 | 2025 | 9601 |
| node03 | node03 | 24129 | 24128 | 24129 | 24130 | 2026 | 9602 |
| node04 | node04 | 24139 | 24138 | 24139 | 24140 | 2027 | 9603 |

```bash
# node01
java -Dorcheng.cluster.node-id=node01 -Dorcheng.cluster.start-port=24109 \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar

# node02
java -Dserver.port=2025 -Dmanagement.server.port=9601 \
  -Dorcheng.cluster.node-id=node02 -Dorcheng.cluster.start-port=24119 \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar

# node03
java -Dserver.port=2026 -Dmanagement.server.port=9602 \
  -Dorcheng.cluster.node-id=node03 -Dorcheng.cluster.start-port=24129 \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar

# node04
java -Dserver.port=2027 -Dmanagement.server.port=9603 \
  -Dorcheng.cluster.node-id=node04 -Dorcheng.cluster.start-port=24139 \
  --add-opens=java.base/jdk.internal.misc=ALL-UNNAMED --add-opens=java.base/java.util.zip=ALL-UNNAMED \
  -jar orcheng-<version>.jar
```

## Docker 启动

```bash
docker run -d --name orcheng \
  -p 2024:2024 -p 24108:24108 -p 9600:9600 -p 24109-24110:24109-24110/udp \
  -v $PWD/data:/orcheng/data -v $PWD/logs:/orcheng/logs \
  -e TZ=Asia/Shanghai \
  orcheng:<version>
```

## 常用配置项

配置可通过 `config/application-*.yml`、命令行 `-D` 系统属性或 `--` 参数指定（Spring 松散绑定）。发行包 `config/` 目录内含配置模板，按需复制改名后使用：`application.yml.template`（通用基础）、`application-single.yml.template`（单节点：broker 内嵌网关）、`application-broker.yml.template`（独立 broker，内嵌网关关闭）、`application-gateway.yml.template`（独立网关）、`log4j2-spring.xml.template`（日志）。后三份为对应形态的**全量配置模板**，列出该形态下全部可配置项及其默认值（注释项为空默认或需按环境填写）。

| 配置项 | 默认值 | 说明 |
|--------|--------|------|
| `start.type` | `broker` | 启动类型：`broker` / `gateway` |
| `server.port` | `2024` | HTTP 端口（REST / OpenAPI） |
| `management.server.port` | `9600` | Actuator 端口 |
| `orcheng.cluster.node-id` | `node01` | 节点 ID，集群内唯一 |
| `orcheng.cluster.seed-nodes` | `127.0.0.1:24109` | 种子节点地址列表（host:membership 端口） |
| `orcheng.cluster.start-port` | `24109` | 锚点端口：membership = start-port |
| `orcheng.cluster.port-offset` | `1`（≥1） | 端口偏移量：业务 +offset、gRPC −offset |
| `orcheng.cluster.advance-host` | 自动探测 | 对外通告地址 |
| `orcheng.broker.network.host` / `port` | 集群通告地址 / 推导：start-port + offset（`24110`） | broker 业务（raft）通信网络 |
| `orcheng.broker.gateway.enable` | `true` | 是否启用 broker 内嵌 gateway（内嵌网关整套配置在 `orcheng.broker.gateway.*`） |
| `orcheng.broker.gateway.network.host` / `port` | 自动探测 / 推导：start-port − offset（`24108`） | 内嵌网关 gRPC 监听 |
| `orcheng.gateway.network.host` / `port` | 自动探测 / 推导：start-port − offset（`24108`） | 独立网关 gRPC 监听 |
| `orcheng.broker.raft.partitioning.partitions-count` | `1` | 分区数 |
| `orcheng.broker.raft.partitioning.replication-factor` | `1` | 副本数 |
| `orcheng.broker.threads.cpu-thread-count` / `io-thread-count` | `max(1, CPU 核数 - 2)` / `2` | broker CPU / IO 线程数 |

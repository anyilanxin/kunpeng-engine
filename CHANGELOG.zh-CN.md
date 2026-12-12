[English](CHANGELOG.md) | 简体中文

# 更新日志

本文件记录项目的所有显著变更。格式遵循 [Keep a Changelog](https://keepachangelog.com/)，条目与仓库提交约定一致（`feat` / `fix` / `refactor` / `perf`）。

## [Unreleased]

### 新增
- 入站连接器所需的流程定义/节点信息查询改由引擎自身经统一只读查询通道提供（不依赖 exporter/外部导出数据）：流程定义分页放开为任意分区可执行（定义经部署分发全分区本地可得——消费方可随机路由分摊读负载；分页游标钉住执行分区），并新增两类查询——流程元素分页（`process-element-page`，遍历 BPMN 解析树，含子流程内嵌套元素与边界事件）与活动实例分页（`activity-instance-page`，新增活动定义索引列族，按流程定义+元素 id 以严格后继游标滚动扫描活跃实例）。消费侧公共组件 `EngineQueryClient` 提供两种路由策略：随机分区（cursor 钉分区）与按拓扑全分区外层循环滚动

- 代为办理（用户任务与流程实例）：
  - 用户任务与流程实例各自新增代办人（`delegateUserId`，sink 导出列 `delegate_user_id`）：记录代替属主（审批人 / 发起人）经手的实际办理人；属主本人经手时为空
  - 授权元数据新增 `actFor` 名单（操作人可代为办理的用户 id）。名单包含属主时，该操作人可以完成任务或取消流程实例，其 id 记为代办人。只要求携带元数据，不依赖授权是否开启
  - 新增设置 / 清空代办人的接口与 SDK 命令，面向未接入授权体系的部署（这种部署下引擎分不清是谁经手的，代办人保持命令设置的值）：`SetUserTaskDelegate`（`newSetUserTaskDelegateCommand().taskId(id).delegateUserId(id).send()`）与 `SetProcessInstanceDelegate`（`newSetProcessInstanceDelegateCommand().processInstanceId(id).delegateUserId(id).send()`）。要求对象存在且已有属主，代办人不能是属主本人；授权开启后仅属主本人或管理员可设置
  - 新增 `SetProcessInstanceStartUser` 接口与 SDK 命令 `newSetProcessInstanceStartUserCommand().processInstanceId(id).startUserId(id).send()`，用于把流程实例过户给他人（如离职交接）。只影响这一条实例：此后经调用活动新建的子实例继承新发起人，已存在的子实例不变；授权开启后仅管理员可修改
  - 关系型 sink 的用户任务表与流程实例表基线新增 `delegate_user_id` 列与索引，流程实例的发起人变更同步到导出行；用旧基线建库的需要重置
- leader 切换期间的请求处理：
  - broker 退位时，在途请求立即以 `LEADER_STEPPED_DOWN`（命令可能已被执行）失败，不再等到调用方超时；leader 转移窗口内的新命令回 `NOT_LEADER`
  - 网关只对"命令确定没有进入日志"的失败自动重试（转移窗口被拒、目标节点没有命令处理器、解析不出分区 leader），退避 20ms 起翻倍、封顶 500ms；等应答超时等结果未知的失败不重试
  - leader 崩溃或被隔离时，网关一旦看到目标分区的 leader 或任期变化，立即终止发往原 leader 的在途请求
  - 跨分区命令改为应答式投递：目标分区写入日志后应答，被拒或对端没有接收器时退避重发，等应答超时不重发
  - leader 转移写屏障：转移前关闭命令入口并冻结引擎至静止，超时或被拒时回滚，老 leader 继续服务
- gRPC 将 `NOT_LEADER`、`LEADER_STEPPED_DOWN` 与被网关终止的在途请求映射为 `UNAVAILABLE`；REST 将后者归为 503

### 变更

- 顶层目录按功能归位，Gradle 命名与目录保持一致：引擎包树由 `orcheng/` 迁到 `engine/`，发行模块由 `dist/` 迁到 `engine/application/`，`connector/apps/` 更名 `connector/application/`。引擎树内的执行引擎分组更名为 `execution/`，三个模块随之更名为 `bpmn-execution`、`dmn-execution`、`script-execution`，`engine-query` 上移一级直接放在引擎树下。根工程更名为 `orcheng`，工程路径与目录一一对应（`:orcheng:x:y` 现为 `:engine:x:y`，`:dist:bootJar` 现为 `:engine:application:bootJar`，`:connector:apps:*` 现为 `:connector:application:*`），IDE 模块名随之变化（如 `orcheng-engine.clients…` 现为 `orcheng.clients…`）。构件坐标、归档文件名、Java 包名与镜像名不变
- 全线自有 XML 命名空间统一为 `http://anyilanxin.com/orcheng/schema/<域>/<版本>` 形态，与建模器工具链对齐：BPMN 扩展命名空间现为 `http://anyilanxin.com/orcheng/schema/bpmn/1.0`，DMN 扩展命名空间为 `http://anyilanxin.com/orcheng/schema/dmn/1.0`（引擎侧此前是 fork 期的异构形态——现与建模器一致，orcheng 前缀的 DMN 扩展属性可跨建模器-引擎往返保留），modeler 标记命名空间为 `http://anyilanxin.com/orcheng/schema/modeler/1.0`；演示文档与测试资源同步（含 http/https 混用一并归一）。OMG 与 bpmn.io 标准命名空间不动，携带旧自有命名空间的文档不再被识别。`XmlQName` 前缀注册表删除一条 fork 期死条目（`schema/1.0/bpmn` 映射 `camunda` 前缀）
- 连接器 element-template schema 校验器钉版改为 `@orcheng/element-templates-json-schema@2026.12.3`（原 2026.11.1 钉版在 `@orcheng` 作用域下并不存在）；控制台 bpmn-js 依赖随之升 `2026.12.3`
- 仓库整体更名为 Orcheng：Java 包根、Maven group 与构件 id、Gradle 插件 id 与模块路径、配置键前缀、BPMN 扩展命名空间、引擎保留变量前缀、客户端与 sink 指标名、Docker 镜像名、监控栈标签与控制台 npm 包名全部由 kunpeng 拼写切换为 orcheng。gRPC 线上包名与服务名、协议编号池与序列化记录格式不受影响。本次为破坏性改名发布：部署需换用新坐标、`orcheng.*` 配置键与镜像名；使用旧扩展命名空间的 BPMN 文件与携带 `__kunpeng_` 保留变量的在途实例不做迁移。控制台的 bpmn-js 依赖与连接器 element-template schema 已切换到重发布的 `@orcheng` npm 包（2026.12.2）
- README 以 Orcheng 品牌亮相：品牌锁版（明暗、中英）、命名由来与配对描述性标题置于页首，品牌资产发布于 `docs/brand`；改名迁移完成前仓库坐标保持不变
- Web 控制台业务监管四表（流程定义/流程实例/用户任务/Job 监控）统一为 JobWorker 管理页同款表格观感：每页一个面板，筛选行、分区选择与页签收进面板顶行，摘要条带实时快照标，通栏页脚承载行数与 cursor 分页。此前四页表格为组件库默认字号且无内框，与集群运维页观感割裂；控制台自有扩展样式表同时由无语义的 `extra.css` 更名为 `gateway-webapp.css`
- 调度中心页改为事件驱动：业务面与管理面的每一次调度计划变化都向全集群广播轻量 `{plane, planId}` 通知，控制台经 SSE 推送，浏览器收到后重新查询调度状态（200ms 内到达的事件合并为一次查询）。此前页面为 15 秒轮询刷新；现仅保留 30 秒兜底轮询覆盖丢通知。管理面调度此前完全没有通知
- Actor 调度器模块改名：`kunpeng/scheduler` → `kunpeng/actor/actor-runtime`（包 `com.anyilanxin.kunpeng.actor.runtime`）；类名不变
- 定时调度框架抽离为独立模块 `kunpeng/actor/actor-scheduling`，由引擎与集群调度子系统共用：此前两侧各持一份同源分叉副本且已漂移，引擎侧的修复未同步到调度子系统侧。两侧各自只保留域适配件（命令元数据信封、指标实现、到期检查器、主 actor 接线）
- 集群调度子系统的调度指标自引擎的 `kunpeng.engine.timers.*` 名族（此前不带分区标签发布，与引擎自身序列撞名）改名到 `kunpeng.cluster.timers.*` 并带 `partition` 标签：`queued`、`lag`、`duration`、`dedup.size`
- 副本因子调增时，计划会对成员选举优先级重新排名：原有成员保持相对先后排在最前，新成员按优先级递减排其后（分区号为奇数时反转顺序），目标优先级取新的副本因子。此前新增成员一律为优先级 1，leader 空缺时所有新成员同刻拉票。只影响此后新生成的计划
- README 双版标题与发行包应用名称统一为「分布式流程编排引擎」（Distributed Process Orchestration Engine），此前为「微服务编排引擎」（Engine for Microservices Orchestration）

### 修复

- 激活的 job 现在携带作用域变量：流推送路径在推送前（激活事件提交之后）把流程/活动作用域变量水合进 job 记录；拉取路径（activate-jobs 命令）在请求未指定变量名列表时返回全量作用域变量。此前两条路径投递的 job 变量集恒为空，把 job 变量绑定到类型化输入的 worker（如连接器运行时）因必填字段缺失直接失败，job 永远无法完成——只能反复重派直至重试耗尽
- 网关把活跃 RPC 流计数器注册进 gRPC 服务器：计数器早已实例化并交给拓扑管理器，但从未挂到 server builder 上，导致 Web 控制台与网关负载 API 的活跃连接、网关负载恒为 0
- Spring Boot 客户端在未配置 `kunpeng.client.plaintext` 时按 `kunpeng.client.grpc-address` 的 scheme 推导连接安全模式：`http://` 地址走明文通道，`https://` 地址（含未配置地址时的默认回落）保持 TLS，显式 `plaintext` 属性仍然最高优先。此前 scheme 被忽略、不设标志位一律 TLS，客户端指向明文引擎网关永远连不上——启动期网关发现一直挂到超时，以 `Unable to discover any reachable gateway` 快速失败
- Web 控制台按当前语义标注节点与分区标识：节点列表列头、节点详情抽屉、分区卡片副标题、分区 chip 悬停提示与分区详情抽屉此前仍用旧的"Source/Node Source ID/Agent Source IDs"措辞（部分写死英文、从未本地化），与后端正名后的字段语义不符；现统一改为"节点序号""资源 ID""代理资源 ID"，并全部收口到 i18n，三种语言一致
- 调度计划执行改为严格串行：进行中 ack（冻结/转移仍在排干）不再当作该步完成，失败步保持链头直到延迟重试终态，后继步骤不再越过未完成的冻结。此前扩容计划可能在源分区冻结前执行引导数据转移，且在恢复步之后才成功的重试会把分区留在无人解冻的冻结态
- 冻结派发在分区已冻结且已落定（如重启恢复冻结标记）时立即完成，不再永远回进行中 ack 无人应答；恢复派发在分区未处于数据手术冻结时显式失败，不再静默成功掩盖乱序
- 发行包启动器现在把命令行参数原样传给应用：`--` 形式的参数（如 `--server.port`、`--spring.config.location`）此前启动 jar 时被静默丢弃，只有 `-D` 系统属性生效
- 默认合并形态（broker 内嵌 gateway）现在与分离形态一样安装致命未捕获异常处理器与 grpc allocator 属性。此前合并形态中崩溃的线程只是死掉，进程留在半死状态
- 集群调度子系统延迟命令：在途去重登记在处理后从不释放，处理回滚的延迟命令不会再被触发（该 key 被永久视为在途）。现改为处理批次结束（无论提交或回滚）即释放登记
- 集群调度子系统延迟命令到期检查对齐引擎检查器契约：扫描停在在途记录上并保留其到期时间，不再全部跳过（全部跳过会使回滚批次失去重试扫描）；扫描出过命令的批次保留一次确认扫描使失败得以重新触发；扫描失败改为让所在调度车道失败重建，不再原地重试
- 跨分区命令发送端随分区退位关闭（此前从不关闭）
- 并发的数据手术冻结请求共享同一个在途 future（此前各自触发一次冻结）
- 用户任务的静态 `candidateGroups`、`candidateUsers` 按逗号拆分。此前走列表求值，纯文本无法求值，任务不会被创建
- `assignee`、`candidateGroups`、`candidateUsers` 表达式求值失败时在任务上挂 incident，不再只打日志。任务停在 `CREATING`（在此之前不能改派、认领、完成），解决 incident 后重新创建
- 活动开始终止时（与 job 取消同点），以及流程实例、用户任务到终态时，同步删除其挂着的 incident：写 `DELETED` 事件，删 incident 行与属主映射，导出面据此更新终态。此前这类 incident 一直挂着，属主行删除后无法再解决
- Web 控制台调度中心执行明细恢复分区关联：执行步骤的分区号改由网关从执行负载（`PLAN_DATA`）解码后随调度查询下发。此前页面按目标拓扑的落位序列对执行明细做位置配对推导分区号，而真实调度计划只包含拓扑差异步骤（数量与顺序都不与全量落位序列对应），导致执行指针粒子上的分区号角标、执行明细行的分区号与分区检视的关联执行全部缺失
- REST 聚合接口的异步底层失败不再以「服务内部错误：CompletionException」透出：全局异常处理器新增 CompletionException 分支，解包根因后按根因类型归类——broker 查询/命令失败透出其携带的错误码与消息（如 leader 未就绪时返回「not found leader」）、leader 变更沿用 503、其余归 500 且类型名取根因；完整堆栈仍记日志。此前这类失败一律落兜底分支，前端只看到无语义的包装类名

## [2026.9.0-alpha1] - 2026-10-20

首个公开 alpha：自研微服务编排引擎——BPMN 2.0 执行、分区事件日志、Raft 复制、gateway/broker 分离、无关系型数据库、sink 日志外发。

### 新增

**引擎与流程执行**

- 完整业务引擎处理链路：协议 Record 与存储层（structpack key-id 自描述帧、RocksDB 持久化）
- 引擎侧表达式求值命令链
- 跨分区命令派发与并行/串行管线（集群调度子系统）
- 启动恢复链：以持久化 committed position 播种 eventlog 恢复，引擎与调度启动时重放已提交事件
- 数据手术首期：双侧单副本冻结排水与幂等状态迁移
- DMN 引擎与系统脚本模块
- 部署的业务扩展数据（resource 级 extendedData）

**Job 系统**

- 分布式 job 推拉派发：稳定会话聚合订阅、竞争消费、broker 侧 byType 扁平索引轮转、deadline 簿记、`/actuator/jobstreams` 观测端点
- 默认流处理器（stream job worker）

**集群与通信**

- 集群通信底座切换 Aeron（UDP 单播、三平面端口模型）；业务通信面独立端口实例与节点端口注册表；自寻址消息经 Aeron IPC 短路
- SWIM 成员实体统一与搭车成员扩散的元数据通道
- leader 权威元数据读取（raft 分区按模式读取、leader 路由读门面、跨分区命令经统一拓扑服务路由）
- 集群消息可观测性（丢弃的广播与无处理者的 subject）

**快照与引导**

- 跨分区 bootstrap 快照传输链（infoSent 状态机、三层校验、分块 CRC）
- 快照存储统一到 bootstrap/merge/raft 三包，带合并结果通知，raft 快照先行拍摄
- raft 快照元数据携带 process/sink 位置与快照时间，真实位置供应者接入快照提供者

**Journal**

- journal 强化：FilePreallocator 段文件预分配、CRC32c 校验和热路径、建段残留文件"删除后重建"加上界

**网关与 API**

- 完整 gateway REST API（Spring Framework 7 原生版本化 `/api/{version}`）；内嵌 gateway 为默认形态（REST 条件装配）
- gateway gRPC 端口自集群 start-port 锚点推导

**Sink 与背压**

- sink 外发子系统：RecordSink SPI 生命周期、位置确认与重试
- rdbms sink：TableName 注册表命名、列名对齐协议 record key、权威 `SINK_POSITION` 位置表、时序流实例行、`tableNameCase`、auto-ddl 表注释
- sink 分区本地查询引擎（`SinkQueryService`）
- sink uber 打包与对接指南
- 业务面准入的 sink 滞后背压闸门

**观测与文档**

- monitor 观测栈（Prometheus + Grafana，六分节单面板）与指标↔面板覆盖门禁
- 中英双语用户指南（启动形态与端口模型）、README 总览图、sink 对接指南、BPMN 2.0.2 规范 PDF

**生态**

- connector 树迁入引擎并接入构建（REST 与脚本连接器开箱即用、runtime、element-template 生成器）
- 客户端 SDK（client-java + Spring Boot starter）

### 变更

- broker-client 合并为单模块（core/business/admin），统一 envelope 与 SBE 传输 schema
- 网络配置拆分 cluster/broker/gateway 三面；dist 装配 profile 收紧
- rdbms sink 不再把位置回推引擎（由权威位置表承接）
- structpack id 管理改为最小空闲分配（移除标记账本）
- BPMN 元素/类型枚举抽取到 bpm-common；DMN 引擎重构
- 客户端 SDK 包迁移至 `com.anyilanxin.kunpeng`
- 三框架消息层基准定案 Aeron 后删除 cluster-netty 模块
- BOM 依赖整体刷新

### 修复

- 网关绑定与通告地址分离：默认通配绑定 + 显式可达通告地址（修"no reachable gateway"）
- 关机链：驱动 TO_INACTIVE 逐层关闭并授予 checker 关闭权威（修关闭期定时任务触碰已释放 RocksDB 事务导致的 JVM 崩溃）
- 长轮询 job 拉取在客户端截止先于轮询窗口到期时不再误判为失败（DEADLINE_EXCEEDED 按空批处理）
- 批量激活扫描尊重 `maxJobsActivate`；失败的激活探针浮出报告；worker 属性缺省时保留 `streamEnabled`
- ActorCell 睡眠后的复查不再无门扫描订阅列表（票差+队列复查）；lane 池关闭改在调度 actor 上执行；drain 批让位不再饿死 actor 控制命令
- SBE 空变长字段解码（length=0 也必须推进 limit）与 job stream wire 编解码字段序
- structpack 零声明容器纯透传不再丢数据
- 资源分发记账与重试语义重设计（ACK 回填分区 id）
- sink：启动失败按 error 级记录日志、恢复位置钳制到日志尾
- 快照调度配置边界与 entry 触发阈值校验；listener 步骤关机容忍缺失的 raft 分区
- 业务面寻址：本节点直读与远端未就绪的有界重解析
- JobLifeCycle wire lookup 补上缺失的 TIME_OUT 分支（回放不再越界异常）

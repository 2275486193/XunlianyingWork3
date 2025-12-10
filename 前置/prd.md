## 🚀 性能监控 SDK 需求文档 (Product Requirement Document)

### 1. 简介 (Introduction)

本文档面向 **Android** 平台，采用 **Kotlin** 语言，定义了高性能、低损耗的客户端性能监控 SDK 的开发需求。该 SDK 旨在捕获并分析应用运行时的**流畅性**和 **ANR (Application Not Responding)** 数据，为优化提供依据。

---

### 2. 技术栈与环境 (Technology Stack & Environment)

* **平台 (Platform):** Android (API 21+)
* **开发语言 (Language):** Kotlin
* **开发环境 (IDE):** Android Studio
* **构建系统 (Build System):** Gradle (建议使用 Kotlin DSL)

---

### 3. 功能模块与基础要求 (Core Functions & Requirements)

#### 3.1. 模块设计与集成

| 编号 | 需求名称 | 描述 | 标准 |
| :---: | :--- | :--- | :--- |
| **3.1.1** | **SDK 独立性** | SDK 必须作为一个独立的 **Android Library Module** (`:performancesdk`) 存在，最终产物为 AAR。 | 宿主 APP 仅通过 Gradle 引入依赖，不直接访问 SDK 内部实现。 |
| **3.1.2** | **演示工程** | 创建一个独立的 **Android Application Module** (`:app`)，用于集成、演示和测试 SDK 的所有功能。 | App 界面应包含触发卡顿（例如：在主线程执行 I/O 或循环）和 ANR 的测试按钮或场景。 |
| **3.1.3** | **初始化 API** | 提供简洁、线程安全的初始化 API。 | **示例：** `PerformanceSDK.init(application: Application, config: Config)` |

#### 3.2. 流畅性监控 (Jank/Lag Monitoring)

**目标：** 准确捕获主线程中耗时操作导致的 UI 渲染丢帧 (Jank)。

| 编号 | 需求名称 | 描述 | 关键技术点 |
| :---: | :--- | :--- | :--- |
| **3.2.1** | **核心检测** | **使用 `Choreographer`** 监控 VSync 信号。计算相邻两次 `doFrame()` 回调之间的时间间隔 ($T_{delta}$)，判断丢帧次数。 | 丢帧数 $N = \text{floor}(T_{delta} / 16.6) - 1$。 |
| **3.2.2** | **Looper 监控** | 结合 `Looper.setMessageLogging()` 监控主线程消息的执行耗时。当耗时超过阈值时，获取主线程堆栈。 | 允许配置卡顿阈值（默认 200ms）。 |
| **3.2.3** | **堆栈采集** | 当 $T_{delta}$ 导致丢帧数过多或 Looper 消息执行超时时，**采集主线程的完整堆栈信息 (Stack Trace)**。 | 堆栈采集必须在**子线程**中执行，防止二次卡顿。 |

#### 3.3. ANR 监控 (Application Not Responding Monitoring)

**目标：** 准确捕获 Android 系统的 ANR 事件，并提供诊断信息。

| 编号 | 需求名称 | 描述 | 关键技术点 |
| :---: | :--- | :--- | :--- |
| **3.3.1** | **核心机制** | **使用 Looper 消息阻塞监控 (Watchdog)**：向主线程发送一个延时 5s 的消息。在子线程中检查此消息是否被及时执行。 | 若消息未及时执行，表明主线程阻塞。 |
| **3.3.2** | **SIGQUIT 信号捕获** | **必须使用 SIGQUIT 信号方案**：通过监听系统向进程发送的 SIGQUIT 信号，在 Native 层捕获信号，并尝试读取或解析 `/data/anr/traces.txt`。 | 捕获成功则使用系统生成的 trace 文件，提高 ANR 堆栈的准确性。 |
| **3.3.3** | **堆栈采集** | ANR 发生时，应采集**所有运行中的线程堆栈 (All Thread Stack Traces)**。 | 包含主线程和所有子线程的状态（如：BLOCKED, WAITING, RUNNABLE）。 |

---

### 4. 数据结构与上报 (Data Structure & Reporting)

#### 4.1. 监控数据结构 (Data Models)

所有数据应为 Kotlin `data class`。

* **配置类 (`Config`):** `jankThresholdMs: Long = 200`, `anrThresholdMs: Long = 5000`。
* **卡顿事件 (`JankEventData`):** `timestamp: Long`, `durationMs: Long`, `stackTrace: String`, `scene: String` (Activity/Fragment Name)。
* **ANR 事件 (`AnrEventData`):** `timestamp: Long`, `allThreadTraces: String`, `isSystemAnr: Boolean` (是否通过 SIGQUIT 捕获), `scene: String`。

#### 4.2. 数据上报接口 (Reporting API)

| 编号 | 需求名称 | 描述 | 标准 |
| :---: | :--- | :--- | :--- |
| **4.2.1** | **Reporter 接口** | 定义一个公开接口 `PerformanceReporter`，包含 `onJank(data: JankEventData)` 和 `onAnr(data: AnrEventData)` 方法。 | SDK 内部调用此接口，宿主 APP 必须实现此接口进行数据持久化或网络上传。 |
| **4.2.2** | **异步处理** | 堆栈采集、数据格式化和调用 `PerformanceReporter` 接口的操作必须在**独立子线程/协程**中安全、异步地执行。 | 使用 `Executors.newSingleThreadExecutor()` 或 Kotlin Coroutines 的 `Dispatchers.IO`。 |

---

### 5. 架构设计与实现细节 (Architecture & Implementation)

* **架构分层:**
    * **Core Layer:** `PerformanceSDK.kt`, `Config.kt`
    * **Monitor Layer:** `JankMonitor.kt`, `AnrMonitor.kt` (包含 Watchdog/Signal Handler)
    * **Reporter Layer:** `PerformanceReporter.kt`, `TraceCollector.kt`
* **堆栈采集工具:** 封装一个 `TraceCollector` 工具类，提供静态方法 `collectStackTrace(thread: Thread): String` 和 `collectAllTraces(): String`。
* **Context 传递:** 确保 SDK 不持有 `Activity Context`，只持有 `Application Context` 以避免内存泄漏。

---

### 6. 交付物 (Deliverables)

| 编号 | 交付物名称 | 交付内容要求 |
| :---: | :--- | :--- |
| **6.1** | **GitHub 仓库** | 包含完整的 Kotlin 源代码 (`:performancesdk`, `:app`)。 |
| **6.2** | **README.md** | 必须包含：**架构设计图解**、**SDK 集成步骤**、**配置示例**、**流畅性/ANR 监控原理简述**。 |
| **6.3** | **演示视频** | 视频中需清晰演示：集成 SDK -> App 正常启动 -> **点击触发卡顿** -> **点击触发 ANR** -> 确认数据在宿主 APP 的 `PerformanceReporter` 中被回调接收。 |
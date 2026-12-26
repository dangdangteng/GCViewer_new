# AGENT.md — GCViewer 项目工作指南

> 面向 AI Agent 的项目速查与协作规范。修改代码前请先读本文档；若行为与文档不符，以源码为准并更新本文档。

## 1. 项目概览

GCViewer 是一个用于**可视化和分析 JVM verbose GC 日志**的桌面工具（Swing GUI + 命令行导出），目标是**支持分析 JDK 25 及以下各版本的 GC 日志**，并兼容 Sun/Oracle/OpenJDK（含 JDK 9+ Unified JVM Logging）、IBM J9、HP-UX、BEA JRockit 与 Go 格式。

| 项目 | 值 |
| --- | --- |
| Maven 坐标 | `com.github.chewiebug:gcviewer:1.37-SNAPSHOT` |
| 语言 / 源码级别 | **Java 25**（最低要求；`maven.compiler.release=25`，class 文件版本 69） |
| 构建 | Maven 3，`mvn clean install` 产出 `target/gcviewer-1.37-SNAPSHOT.jar` |
| 运行期依赖 | **无**（仅 JDK 标准库；JUnit 4.13.2 / Hamcrest 2.2 / Mockito 4.3.1 仅 test scope） |
| 许可证 | GNU LGPL 2.1（`LICENSE.txt`） |
| 主入口 | `com.tagtraum.perf.gcviewer.GCViewer`（manifest `Main-Class`） |
| UI 技术 | Java Swing + 自绘 Chart（`view/renderer`），无第三方 UI 库 |
| 规模 | 主代码 154 个 `.java`（约 20,500 行），测试 70 个 `.java`（约 10,300 行），测试日志样本 149 个 |
| CI / 发布 | 无（已移除失效的 Travis CI、GPG 凭证与发布 profile；本地用 `mvn clean verify javadoc:javadoc` 验证） |

**两种运行模式**（见 `GCViewer.doMain()`）：
- 0 或 1 个位置参数 → 启动 GUI（1 个参数时自动加载该文件或 URL）
- ≥2 个位置参数 → 命令行导出，`-t PLAIN|CSV|CSV_TS|SIMPLE|SUMMARY` 可选，`-t` 可在任意位置；多个日志用 `;` 分隔表示轮转日志序列（`GcResourceSeries`）
- 退出码：`0` 成功、`-1` 导出失败、`-2` 参数解析失败、`-3` 参数过多

## 2. 构建、测试与验证

使用 **JDK 25**（本机路径：`/Users/saber-opensource/Library/Java/JavaVirtualMachines/graalvm-jdk-25.0.1+8.1/Contents/Home`）：

```bash
JAVA_HOME=<JDK25_HOME> PATH="$JAVA_HOME/bin:$PATH" mvn clean test
JAVA_HOME=<JDK25_HOME> PATH="$JAVA_HOME/bin:$PATH" mvn clean verify javadoc:javadoc
JAVA_HOME=<JDK25_HOME> PATH="$JAVA_HOME/bin:$PATH" mvn clean install
```

**已验证基线**：`mvn clean verify javadoc:javadoc` 全绿；`Tests run: 475, Failures: 0, Errors: 0, Skipped: 3`。

**JaCoCo 覆盖率门槛**（`pom.xml` 的 `check` execution，绑定 `verify` 阶段）：指令 ≥70%、类 ≥80%（未覆盖类数 ≤35）、行 ≥70%、分支 ≥50%、方法 ≥70%、复杂度 ≥50%。任何改动都不能拉低这些指标。

**JDK 25 兼容要点**：
- Mockito 必须保持 **4.3.1**：5.x（实测 5.17.0）在 JDK 25 下无法对 `java.net.HttpURLConnection` 等 JDK 内部类做内联 mock，会导致 15 个测试失败。
- `jdk9plus-build` profile 激活区间为 `[9,)`，启用 `maven-jdeps-plugin` 的 `jdkinternals` 检查；当前版本在 JDK 25 上通过。
- `buildnumber-maven-plugin` 在 `validate` 阶段运行，无 `.git` 目录时仍能构建（版本显示 `n/a`）。

**已修复的历史问题**：
- `AbstractGCEvent.Type` 的 `TYPE_MAP` 静态初始化顺序错误已修复（声明移至 `Type` 类首，先于所有静态常量构造）。
- 重建了仓库缺失的 HP-UX 测试样本 `src/test/resources/hp/SampleHP-UX1_3.txt`（135 行）与 `SampleHP-UX1_4_1.txt`（4 行），恢复 `TestDataReaderHPUX1_2` / `TestDataReaderHPUX1_4_1`。
- 基于真实 OpenJDK 25 G1 日志补充了 `sample-ujl-jdk25-g1-gc-defaults.txt` 与 `TestDataReaderUJLG1JDK25`，并修复 `DataReaderUnifiedJvmLogging.PATTERN_DECORATORS` 中贪婪括号匹配吞掉 JDK 25 `(Evacuation Failure: Allocation)` 事件尾部内存信息的问题（改为非贪婪 `\\(.+?\\)`）。

## 3. 目录与架构

包根：`src/main/java/com/tagtraum/perf/gcviewer/`

| 包 | 职责 | 关键类 |
| --- | --- | --- |
| 根包 | 入口与 CLI 参数解析 | `GCViewer`、`GCViewerArgsParser`、`GCViewerArgsParserException` |
| `imp/` | **日志解析层**（29 个类），按 JVM/格式划分 | `DataReaderFacade`、`DataReaderFactory`（`FORMAT_RULES` 有序规则表 + `detectJRockit`）、`DataReader`、`AbstractDataReader`、`AbstractDataReaderSun`、`DataReaderUnifiedJvmLogging`、`GcLogType`、`MonitoredBufferedInputStream` |
| `model/` | 领域模型与全部统计指标 | `GCModel`、`AbstractGCEvent`（含 `Type`/`ExtendedType`/`Generation`/`Concurrency`/`GcPattern`/`CollectionType`）、`GCEvent`、`GCEventUJL`、`G1GcEvent`、`ConcurrentGCEvent`、`VmOperationEvent`、`GCResource`、`GcResourceFile`、`GcResourceSeries` |
| `exp/` + `exp/impl/` | 导出层（CSV/CSV_TS/PLAIN/SIMPLE/SUMMARY/PNG） | `DataWriter`、`DataWriterType`、`DataWriterFactory`（switch 表达式）、`AbstractDataWriter`、`SummaryDataWriter`、`PNGDataWriter` |
| `ctrl/` + `ctrl/impl/` + `ctrl/action/` | 控制器与菜单动作（GUI 加载、轮询 watch、系列加载、拖拽） | `GCViewerGuiController`、`GCModelLoader*`、`GcSeriesLoader`、`Export`、`OpenFile`、`Watch` |
| `view/` + `view/model/` + `view/renderer/` | Swing 视图、图表与渲染器（13 个 renderer） | `GCViewerGui`、`GCDocument`、`ModelChartImpl`、`ModelMetricsPanel`、`ModelDetailsPanel`、`SimpleChartRenderer`、`ChartRenderer` |
| `math/` | 统计与回归 | `DoubleData`、`DoubleDataPercentile`、`IntData`、`RegressionLine`、`Sum` |
| `util/`、`log/` | 时间/数字/内存解析、国际化、构建信息、GUI 日志输出 | `NumberParser`、`DateHelper`、`MemoryFormat`、`LocalisationHelper`、`BuildInfoReader`、`TextAreaLogHandler` |

资源：`src/main/resources/localStrings*.properties`（默认英文 + `de`/`fr`/`sv` 四套翻译）、`images/`；根目录 `README.md` 与 `LICENSE.txt` 由 Maven resources 打入 jar 的 `META-INF/`。

**核心数据流**：

```
GCResource (File / URL / Series)
  → DataReaderFacade.loadModel()          // 统一错误处理、进度监听、HTTP/GZIP、系列聚合
  → DataReaderFactory.getDataReader()     // 探测 GZIP，按 4KB 样本顺序匹配 FORMAT_RULES（最多 100 次尝试）
  → 具体 DataReader.read()                // 逐行解析，构造事件并调用 model.add(event)
  → GCModel                               // 在 add() 中增量计算统计、暂停、吞吐量、斜率、分位数
  → DataWriterFactory / GUI 渲染器         // 导出文件或绘制图表
```

## 4. 关键领域约定

1. **单位与类型**：`AbstractGCEvent` 中 `preUsed`/`postUsed`/`total` 为 **`int`，单位 KB**；`timestamp` 与 `pause` 为 **`double`，单位秒**（`pause` 常为小数秒，`timestamp` 为自启动起的秒数）；`datestamp` 为 `ZonedDateTime`。测试里常见 `1024 * 14` 表示 14 MB。
2. **事件分类**：`Generation`（`YOUNG`/`TENURED`/`PERM`（含 Metaspace）/`ALL`/`OTHER`）、`Concurrency`（`SERIAL`/`CONCURRENT`）、`CollectionType`（`COLLECTION`/`VM_OPERATION`/`CONCURRENCY_HELPER`/`CONCURRENT_COLLECTION`）、`GcPattern`（决定解析模板）。新格式应先在 `AbstractGCEvent.Type` 中定义 `Type` 常量并绑定这些属性。
3. **Full GC 判定**：事件名含 "full gc"，或一次收集涉及多个代（young、old、permgen/metaspace）。详见 `README.md` 的 "Full gc pauses" 章节。
4. **模型统计入口**：所有解析出的事件必须通过 `GCModel.add(AbstractGCEvent<?>)` 注册；`add()` 会分流到 `addGcEvent` / `addConcurrentGcEvent` / `addVmOperationEvent` 并增量更新全部指标。不要绕过它直接填充列表。
5. **日志约定**：解析器必须使用 `getLogger()`（即 `gcResource.getLogger()`），这样 GUI 的 "Parser" 标签页才能显示解析警告；不要用 `Logger.getLogger(...)` 自建 logger。读取循环应检查 `shouldContinue()`（支持取消）。
6. **编码**：`AbstractDataReader` 以 `StandardCharsets.US_ASCII` 读取输入流；`DataReaderFactory` 同样以 `US_ASCII` 解码探测样本。因为 `java.text.Format` 的签名约束，`MemoryFormat`/`TimeFormat`/`FormattedValue` 的 `StringBuffer` 参数不能改为 `StringBuilder`。
7. **GUI 与本地化**：面向用户的文本走 `LocalisationHelper.getString(key)`，新增文本需同步 `localStrings.properties` 及其他语言文件。GUI 测试需要图形环境（CI 使用 Xvfb，`DISPLAY=:99.0`）。
8. **macOS 桌面集成**：`OSXSupport.initializeMacOSX` 仅使用标准 `java.awt.Desktop`（About/Quit/Preferences）与 `java.awt.Taskbar`（Dock 图标）；旧 `com.apple.eawt` 反射与 `OSXAdapter` / `OSXFullScreen` 已移除，勿再引入（该类在 JDK 25 被 `java.desktop` 模块封装）。

## 5. 如何做常见改动

- **新增一种 GC 日志格式**：
  1. 在 `src/test/resources/<格式目录>/` 放真实日志样本（参考 `openjdk/`、`ibm/`、`jrockit/`、`unified-jvm-logging/`）。
  2. 在 `AbstractGCEvent.Type` 添加所需事件类型常量（确保 `TYPE_MAP` 在类首先于所有常量初始化）。
  3. 在 `imp/` 下新增 `DataReader` 实现（通常继承 `AbstractDataReader` 或 `AbstractDataReaderSun`），实现 `read()` 并调用 `model.add(...)`。
  4. 在 `DataReaderFactory.FORMAT_RULES`（有序 `List<FormatRule>`）中追加规则，位置需保证更特殊的格式先匹配；JRockit 的多版本判定在 `detectJRockit()` 中单独处理。
  5. 新增 `TestDataReader*` 测试类，使用 `UnittestHelper.getGCModelFromLogFile(file, FOLDER.X, ExpectedReader.class)`（自动校验 reader 类型且不允许 WARNING 日志）和 `UnittestHelper.testMemoryPauseEvent(...)` 断言事件属性；同时更新 `TestDataReaderFactory` 的识别测试。
- **扩展 UJL 正则时**：`DataReaderUnifiedJvmLogging.PATTERN_DECORATORS` 中括号部分使用非贪婪 `\\(.+?\\)`，避免把 JDK 25 G1 事件尾部内存信息吞入 `<type>`；修改后务必跑全量测试（含 ZGC `Allocation Stall` 与 JDK 25 样本）。
- **新增/修改导出格式**：在 `DataWriterType` 加枚举值，在 `exp/impl/` 实现 `DataWriter`（通常继承 `AbstractDataWriter`），并在 `DataWriterFactory.getDataWriter()` 的 switch 表达式中注册；注意同步 `GCViewer.usage()` 与 `-t` 帮助。
- **修改统计指标**：定位 `GCModel` 中对应的 `add*`/`get*` 方法，补充 `src/test/java/.../model/TestGCModel.java` 用例；注意保持与 `README.md` 的指标说明一致。
- **代码风格**：Java 25 语法（switch 表达式、record、lambda、`List.of`、`Stream.toList()`、`SequencedCollection.reversed()`）、4 空格缩进、JUnit 4 + Hamcrest `assertThat`（`org.junit.Assert.assertThat`）+ Mockito 4.3.1；测试类命名混用 `Test*` 与 `*Test`（Maven Surefire 默认两者均识别）。改动尽量局部，避免大面积格式化。

## 6. 其他参考

- `README.md`：支持格式清单、图表元素、全部指标定义、已知限制、CLI 用法。
- `.gitattributes`：跨行尾规范化配置；`LICENSE.txt`：GNU LGPL 2.1 许可文本（与 `README.md` 一同打入 jar 的 `META-INF/`）。
- `packaging/macos/build-app.sh`：在 Intel Mac（x86_64）上用 `jlink` + `jpackage` 构建自带 JDK 25 运行时的 `dist/GCViewer.app` 与 `dist/GCViewer-1.37.0-intel.dmg`；JDK 25 路径可由 `GCVIEWER_JDK25` 覆盖。

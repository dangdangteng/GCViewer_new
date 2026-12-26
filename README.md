# GCViewer 1.37-SNAPSHOT

GCViewer 是一款用于**可视化与分析 JVM 详细 GC 日志**的免费工具，支持 Sun / Oracle / OpenJDK、IBM、HP-UX、BEA JRockit 以及 Go 的 GC 日志，基于 GNU LGPL 发布。

> **版本目标：支持分析 JDK 25 及以下各版本的 GC 日志。** 项目已基于 **JDK 25** 重构，最低运行/构建要求为 JDK 25；可解析的日志覆盖 JDK 9–25 的统一 JVM 日志（Unified JVM Logging）以及 JDK 8 及更早版本的传统日志格式，并包含真实 JDK 25 日志的回归测试。遇到未覆盖的新事件欢迎提交样本日志。

## 快速开始

**运行要求**：最低 **JDK 25**（编译目标 Java 25）。GCViewer 本身需运行在 JDK 25 或更高版本上，但可以分析 JDK 25 及以下所有受支持版本产出的 GC 日志（含 JDK 8 及更早版本）。

启动图形界面：

```bash
java -jar gcviewer-1.3x.jar
java -jar gcviewer-1.3x.jar gc.log          # 启动时直接加载日志
```

命令行生成报告（含可选的图表图片）：

```bash
java -jar gcviewer-1.3x.jar gc.log summary.csv [chart.png] [-t PLAIN|CSV|CSV_TS|SIMPLE|SUMMARY]
```

开启 GC 日志轮转（`-XX:+UseGCLogFileRotation` 或 `-Xlog` 的 `filecount`/`filesize`）时，可用分号一次载入整组轮转日志，GCViewer 会按时间顺序合并为一条时间线：

```bash
java -jar gcviewer-1.3x.jar "gc.log.0;gc.log.1;gc.log.2;gc.log.current" summary.csv [chart.png]
java -jar gcviewer-1.3x.jar "gc.log.0;gc.log.1" summary.csv chart.png -t SUMMARY
```

同样支持在命令行传入 `http(s)` URL 作为日志来源。

## 为你的 JDK 开启 GC 日志

### JDK 9–25（统一 JVM 日志，推荐）

JDK 9 起统一使用 `-Xlog`。GCViewer 对以下装饰项（decoration）组合提供解析支持：

| 用途 | JVM 参数 | 说明 |
| --- | --- | --- |
| 默认配置 | `-Xlog:gc:file="gc.log"` | 使用默认装饰项（uptime, level, tags），开箱即用 |
| 最小显式配置 | `-Xlog:gc=info:file="gc.log":tags,uptime,level` | 必须包含 `tags`、`uptime`、`level` |
| 最详细配置 | `-Xlog:gc*=trace:file="gc.log":tags,time,uptime,level` | 增加时间装饰；额外的 tag 会被忽略，但**额外的装饰项（如 `pid`、`tid`）会导致解析失败** |

推荐生产配置（兼顾绝对时间戳与解析器兼容性）：

```bash
-Xlog:gc=info:file=/var/log/app/gc.log:time,uptime,level,tags
```

若需日志轮转，可追加 `:filecount=32,filesize=64m`（JDK 10+ 支持）。GCViewer 的 UJL 解析器覆盖 Serial、Parallel、CMS、G1、Shenandoah、ZGC（含分代 ZGC）等收集器的 `gc` 标签事件；其中 `gc,start`、`gc,heap`、`gc,metaspace` 等标签会被解析，其余标签及 debug/trace 级别输出会被忽略。

### JDK 8 及以下（传统 verbose:gc 格式）

```bash
-Xloggc:<file> -XX:+PrintGCDetails -XX:+PrintGCDateStamps
```

可选加上 `-XX:+PrintGCApplicationStoppedTime`（用于统计 safepoint 额外开销）、`-XX:+PrintGCCause`、`-XX:+UseGCLogFileRotation`。部分旧版 JDK 使用 `-verbose:gc`、`-Xverbosegc` 或 `-verbose:memory`，详见下节。

## 支持的日志格式

| JVM / 版本 | 开启方式 | 支持情况 |
| --- | --- | --- |
| OpenJDK 9–25 | `-Xlog:gc`（统一 JVM 日志） | Serial / Parallel / CMS / G1 / Shenandoah / ZGC |
| Oracle / OpenJDK 8 | `-Xloggc:<file> -XX:+PrintGCDetails [-XX:+PrintGCDateStamps]` | 含 G1、CMS、Parallel、Shenandoah |
| Sun / Oracle 6 / 7 | `-Xloggc:<file> [-XX:+PrintGCDetails] [-XX:+PrintGCDateStamps]` | 含 G1 与 CMS |
| Sun 1.4 / 1.5 | `-Xloggc:<file> [-XX:+PrintGCDetails]` | 支持 |
| Sun 1.2.2 / 1.3.1 / 1.4 | `-verbose:gc` | 支持（部分无时间戳） |
| IBM JDK 1.3.0 / 1.3.1 / 1.4.2 | `-verbose:gc` | 支持 |
| IBM J9 5.0 / R26 / R27 / R28 | `-verbose:gc` | XML 格式，支持 |
| IBM iSeries Classic JVM 1.4.2 | `-verbose:gc` | 支持 |
| HP-UX JDK 1.2 / 1.3 / 1.4.x | `-Xverbosegc` | 支持 |
| BEA JRockit 1.4.2 / 1.5 / 1.6 | `-verbose:memory [-Xverbose:gcpause,gcreport] [-Xverbosetimestamp]` | 支持 |
| Go 运行时 | `GODEBUG=gctrace=1` | 基础支持 |

非统一日志的 Oracle JDK 以 `-Xloggc:<file> -XX:+PrintGCDetails -XX:+PrintGCDateStamps` 效果最佳；其余参数产生的部分信息会被忽略，详情见 `DataReaderSun1_6_0.java` 的类注释。

## 分析结果

界面分为左侧图表与右侧数据面板，另有两个标签页展示事件明细与解析器日志。

### 图表

第一个标签页展示 GC 时间线，包含：

- **Full GC 竖线**：每次 Full GC 处一条黑线
- **增量 GC 竖线**：每次 Incremental GC 处一条青色线
- **GC 时长折线**：绿线，表示各次 GC 的停顿长度
- **GC 时长矩形**：黑色（Full GC）、蓝色（initial mark）、橙色（remark）、红色（VM operation，即 "application stopped..."）、灰色（普通 GC）、浅灰（Incremental GC）
- **总堆**：红线，堆容量
- **老年代 / 年轻代**：品红 / 橙色面积（需 `-XX:+PrintGCDetails`）
- **已用堆**：蓝线
- **Initial mark 水位线**：黄线，记录 "initial-mark" 事件发生时的堆占用（CMS / G1 等并发收集器）
- **并发收集周期**：青色竖线标记开始（concurrent-mark-start），粉色竖线标记结束（CMS-concurrent-reset / G1 concurrent-cleanup-end）

### 事件详情

第二个标签页按事件类型汇总解析结果。例如：

```
24.187: [GC 24.188: [ParNew: 93184K->5464K(104832K), 0.0442895 secs] \
93184K->5464K(1036928K), 0.0447149 secs] \
[Times: user=0.39 sys=0.07, real=0.05 secs]
```

显示为一行 `GC ParNew: <事件数>, <最短停顿>, <最长停顿>...`；而

```
4183.962: [Full GC 4183.962: [CMS: 32957K->40326K(932096K), 2.3313389 secs] \
76067K->40326K(1036928K), [CMS Perm : 43837K->43453K(43880K)], 2.3339606 secs] \
[Times: user=2.33 sys=0.01, real=2.33 secs]
```

显示为 `Full GC; CMS; CMS Perm <事件数> ...`。每行保留日志中可识别的事件文本，便于熟悉原始日志的用户定位问题。

- **median、75th...**：中位数、75 分位数等停顿分布统计
- **Gc pauses**：所有非 Full GC 的 stop-the-world 停顿
- **Full gc pauses**：GCViewer 认定为 "Full GC" 的停顿。判定标准：事件名包含 "full gc"，或一次收集涉及多个代（young、old、permgen / metaspace）
- **VM operations overhead (safepoint pauses)**：仅在开启 `-XX:+PrintGCApplicationStoppedTime` 时出现。GCViewer 只计算 safepoint 停顿超出紧邻 GC 停顿的**额外开销**，例如 `Total time... 0.0010682s` 减去前一条 GC 停顿 `0.0009340s` 得到 `0.0001342s`；若前一条不是 GC 停顿，则整段 safepoint 停顿都计入此项
- **Concurrent GCs**：并发收集周期耗时，此期间应用线程仍在运行

### 解析器日志

第三个标签页显示解析过程的警告与提示信息，排查日志格式兼容问题时请先看这里。

## 数据面板

部分基于均值的指标会同时给出标准差；当标准差相对均值过大时，数值会置灰，提示实际值分布离散。

### Summary（摘要）

- **Footprint**：最大内存分配量
- **Max heap after conc GC**：并发 GC 后的最大堆占用
- **Max tenured after conc GC**：并发 GC 后的最大老年代占用（附占老年代 / 总堆百分比）
- **Max heap after full GC**：Full GC 后的最大堆占用，反映最大存活对象集，可用于确定堆大小
- **Freed Memory / Freed Mem/Min**：累计释放内存 / 每分钟释放内存
- **Total Time**：日志采集总时长（需日志含时间戳）
- **Acc Pauses**：所有 GC 停顿累计时长
- **Throughput**：应用未用于 GC 的时间百分比
- **Full GC Performance / GC Performance**：Full GC /  Minor GC 的性能统计

### Memory（内存）

- **Total / Tenured / Young / Perm heap (usage / alloc max)**：各区域最大使用量 / 最大分配量（Java 8 起 Perm 对应 Metaspace）
- **Max / Avg tenured after conc GC**、**Max / Avg heap after conc GC**：并发收集后的内存水位
- **Max / Avg after full GC**、**Avg after GC**：Full GC / Minor GC 后的平均堆占用
- **Freed Memory / Freed by full GC / Freed by GC**：总释放量及按 Full / Minor GC 拆分
- **Avg freed full GC / Avg freed GC**：每次 Full / Minor GC 平均释放量
- **Avg rel inc after FGC / GC**：相邻两次 Full / Minor GC 之间堆占用的平均相对增长；`Avg rel inc after GC` 加上 `Avg freed GC` 可粗略推算年轻代大小（未开启 PrintGCDetails 时有用）
- **Slope full GC / Slope GC**：Full GC 后堆占用的回归线斜率，用于判断基础存活集的长期增长趋势；`Slope GC` 为两次 Full GC 之间 Minor GC 斜率的加权平均
- **initiatingOccFraction (avg / max)**：CMS / 并发收集器触发 initial mark 时老年代的平均 / 最大占用率（可用 `-XX:CMSInitiatingOccupancyFraction` 调整）
- **avg promotion / total promotion**：每次 / 累计从年轻代晋升到老年代的对象大小（需 PrintGCDetails）

### Pause（停顿）

- **Acc Pauses / Number of Pauses / Avg Pause / Min / max Pause**：所有 GC 停顿的总时长、次数、平均值、最小 / 最大值
- **Avg / Min / max pause interval**：相邻停顿的平均 / 最小 / 最大间隔
- **Acc full GC / Number of full GC pauses / Avg full GC / Min / max full GC pause / Min / max full GC pause interval**：Full GC 停顿的对应统计
- **Acc GC / Number of GC pauses / Avg GC / Min / max GC pause**：Minor GC 停顿的对应统计

## 导出格式

| 格式 | 说明 |
| --- | --- |
| `CSV` | 逗号分隔，适合导入电子表格；不会导出全部数据 |
| `CSV_TS` | 使用 Unix 时间戳，每个 GC 事件一行 |
| `PLAIN` | GC 日志的纯文本表示；由 Sun / Oracle 日志生成时通常兼容 HPjmeter |
| `SIMPLE` | 极简格式 `<事件名> <距启动秒数> <停顿时长>`，兼容 gchisto |
| `SUMMARY` | 完整摘要，内容与数据面板一致 |
| `PNG` | 命令行第三参数或 GUI 导出的图表图片 |

## 已知限制

- **IBM JDK**：确保日志每一行信息未被折行；IBM 格式包含的信息远多于 GCViewer 可视化的部分
- **Sun JDK 1.3.1 / 1.4 的 `-verbose:gc`**：不提供时间戳，因此无法计算 Total Time、Throughput 和 Freed Mem/Min
- **JDK 6 / 7 / 8 的 CMS 与 G1**：并发事件有时会与 stop-the-world 收集混在同一行，部分情况下解析器可恢复，否则会报错
- **BEA JRockit 1.4.2 / 1.5 / 1.6**：并发回收的垃圾可能未准确反映在数据面板中
- **JDK 18–25 的新日志事件**：已通过真实 OpenJDK 25 G1 日志验证（包括 `(Evacuation Failure: Allocation)` 等新增后缀），但其他收集器或更新版本新增的事件名称可能尚未纳入解析规则，会在解析器日志中给出警告；遇到此类日志请提交样本

## 国际化

提供英文（默认）、德文、法文、瑞典文四套 `localStrings*.properties`。欢迎补充其他语言翻译。

## 从源码构建（JDK 25）

需要 Maven 3 与 **JDK 25**（最低要求，源码与编译目标均为 Java 25）：

```bash
mvn clean install
```

可执行 jar 生成于 `target/` 目录。执行完整验证（含 JaCoCo 覆盖率门槛与 Javadoc）：

```bash
mvn clean verify javadoc:javadoc
```

### 打包为 Intel macOS 应用

在 Intel Mac（x86_64）上，使用 JDK 25 可生成自带裁剪运行时的原生 `.app` 与 `.dmg`（无需用户另行安装 Java）：

```bash
./packaging/macos/build-app.sh
```

产物位于 `dist/GCViewer.app` 与 `dist/GCViewer-1.37.0-intel.dmg`。若 JDK 25 不在默认位置，可通过 `GCVIEWER_JDK25` 指定其 `Contents/Home` 路径。

## 时间轴起点与绝对时间

若已知应用与 GC 日志的启动时刻，可在时间标尺上右键输入起始时间。使用 `-XX:+PrintGCDateStamps`（传统格式）或带 `time` 装饰的 `-Xlog`（JDK 9+）时，GCViewer 会自动从日志中推断建议的起始时间。

## 报告问题与贡献

如果你打算提交较大改动，建议先发 Issue 沟通。提交缺陷报告时请附上：

- 问题描述
- 生成日志的 JVM 厂商与版本（如 OpenJDK 25）
- 完整的 GC 相关 JVM 参数
- 一份可复现的样本 GC 日志

Issue 地址：<https://github.com/chewiebug/GCViewer/issues>；也可发邮件至 gcviewer-info@googlegroups.com。开发者可直接 fork 并发送 Pull Request。

---

Hendrik Schreiber 编写了 1.29 之前的 GCViewer；此后的版本基于其出色工作继续发展。  
Joerg Wuethrich · <https://github.com/chewiebug/GCViewer> · gcviewer@gmx.ch

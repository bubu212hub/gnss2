# GNSS RINEX 全功能解析系统

用浏览器检查卫星观测数据、追踪异常时刻，并根据 GPS 广播星历计算接收机位置。系统将 RINEX 文件整理为按时间和卫星编号索引的记录，支持图表对比和 CSV 导出。

**独立开发 · 计算机软件著作权已登记**  
Java 17 · Spring Boot 3.5.6 · Orekit 13.1.2 · Chart.js

[快速启动](#快速启动) · [分析示例](#分析示例) · [接口与源码](#接口与源码)

## 从文件到结果

| 想回答的问题 | 所需输入 | 可查看的结果 |
| --- | --- | --- |
| 测站在哪些时刻观测到了哪些卫星？ | 观测文件 | 测站名、观测类型、各历元的卫星和观测值 |
| 广播星历中记录了什么？ | 导航文件 | 卫星编号、参考时刻和星历参数 |
| 某颗卫星的观测是否出现突变？ | 双频观测文件 | GF 和 MW 组合序列、疑似周跳时刻、原始与平滑伪距曲线 |
| 哪些时刻能解算接收机位置？ | 同时段的观测文件与 GPS 导航文件 | 地心地固坐标系（ECEF）下的 X、Y、Z 和以米表示的接收机钟差 |

## 快速启动

准备 JDK 17、Maven 和已解压的 [Orekit 辅助数据](https://gitlab.orekit.org/orekit/orekit-data)。将下方路径改为实际的数据根目录，目录内应能找到 UTC 与闰秒等时间数据。启动参数会覆盖仓库中的本机路径。

```bash
git clone https://github.com/bubu212hub/gnss2.git
cd gnss2
mvn clean package
java -jar target/gnss.war --orekit.data.path="/path/to/orekit-data-main"
```

启动后访问 [本地分析页面](http://localhost:8080/index.html)。Windows 路径可以写成 `D:/data/orekit-data-main`。图表依赖从 jsDelivr 加载的 JavaScript 文件。

## 分析示例

### 排查一次观测突变

1. 上传观测文件，先检查卫星编号、观测时段和可用观测类型。每个采样时刻称为一个历元。
2. 选择一颗卫星，对照无几何组合（GF）和 MW 组合的相邻历元变化。任一变化超过相应的自适应阈值时，程序标记疑似周跳。
3. 在同一时刻对照原始伪距与 Hatch 平滑曲线。平滑窗口上限为 100 个历元，检测到周跳时重新开始累计。
4. 导出质量分析 CSV，按卫星编号和时间复核异常前后的记录。原始值、平滑值、MW 与 GF 各占一列。

**解读提示**　检测器按 `L1`、`L2`、`C1`、`C2` 精确匹配观测类型。如果文件使用 `L1C` 等三字符代码，先检查类型映射和有效序列长度。空序列或零次告警都不足以证明观测连续。

### 核对单点定位结果

选择时间重叠的观测文件和导航文件，运行伪距单点定位（SPP）。程序按历元匹配 GPS 广播星历，使用迭代最小二乘估计位置和接收机钟差。定位模块直接读取观测文件，和上面的平滑分析分开运行。

导出定位 CSV 后，先对齐输入和输出时间。可用卫星不足四颗或解算失败的历元可能缺失。可用「输出历元数 ÷ 输入历元数」检查覆盖率，定位精度则需要与参考坐标或参考轨迹比较。

## 接口与源码

以下接口均使用 `POST` 和 `multipart/form-data`。当前配置的单文件和整次请求大小上限均为 200 MB。

| 路径 | 文件字段 | 对应实现 |
| --- | --- | --- |
| `/gnss/uploadObs` | `file` | [观测文件解析](src/main/java/com/example/gnss/service/RinexObservationService.java) |
| `/gnss/uploadNav` | `file` | [导航文件解析](src/main/java/com/example/gnss/service/RinexNavigationService.java) |
| `/gnss/detectCycleSlip` | `file` | [周跳检测](src/main/java/com/example/gnss/algorithms/CycleSlipDetector.java) |
| `/gnss/analyzeSmoothing` | `file` | [伪距平滑](src/main/java/com/example/gnss/service/GnssAlgorithmService.java) |
| `/gnss/calculateSpp` | `obsFile`、`navFile` | [单点定位](src/main/java/com/example/gnss/service/SppService.java) |

用本地文件调用定位接口，将示例文件名替换为实际路径。

```bash
curl -F "obsFile=@sample.obs" -F "navFile=@sample.nav" http://localhost:8080/gnss/calculateSpp
```

[接口控制器](src/main/java/com/example/gnss/GnssController.java) · [图表与 CSV 导出](src/main/resources/static/index.html) · [Orekit 数据配置](src/main/java/com/example/gnss/config/OrekitConfig.java)

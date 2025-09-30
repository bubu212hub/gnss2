package com.example.gnss;

import com.example.gnss.dto.NavFileInfo;
import com.example.gnss.dto.ObsFileInfo;
import com.example.gnss.service.RinexNavigationService;
import com.example.gnss.service.RinexObservationService;
import org.orekit.files.rinex.observation.ObservationData;
import org.orekit.files.rinex.observation.ObservationDataSet;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.files.rinex.observation.RinexObservationHeader;
import org.orekit.files.rinex.navigation.RinexNavigation;
import org.orekit.files.rinex.navigation.RinexNavigationHeader;
import org.orekit.gnss.SatInSystem;
import org.orekit.propagation.analytical.gnss.data.GPSLegacyNavigationMessage;
import org.orekit.time.TimeStamped;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.*;

/**
 * GnssController: 解析 .obs 和 .nav 文件并返回 DTO（适合 JSON 渲染）
 */
@RestController
@RequestMapping("/gnss")
public class GnssController {

    @Autowired
    private RinexNavigationService rinexNavigationService;

    @Autowired
    private RinexObservationService rinexObservationService;

    /**
     * 上传并解析观测文件 (.obs)
     */
    @PostMapping("/uploadObs")
    public ObsFileInfo uploadObsFile(@RequestParam("file") MultipartFile file) throws Exception {
        System.out.println("=== 开始解析观测文件: " + file.getOriginalFilename() + " ===");

        try {
            // 临时写入磁盘
            File tempFile = File.createTempFile("rinex-", ".obs");
            file.transferTo(tempFile);
            System.out.println("临时文件创建成功: " + tempFile.getAbsolutePath());

            // 使用 service 解析出 RinexObservation
            System.out.println("开始调用 RinexObservationService 解析文件...");
            RinexObservation obs = rinexObservationService.parseObsFile(tempFile);
            System.out.println("文件解析成功，获取到 RinexObservation 对象");

            // 头部信息
            RinexObservationHeader header = obs.getHeader();
            System.out.println("获取到文件头信息");

            String markerName = header.getMarkerName();
            // 注意：部分 header 字段在不同 RINEX / Orekit 版本上名字略有不同，按你项目的 API 调整
            String observerName = header.getObserverName();
            String agencyName = header.getAgencyName();
            String receiverNumber = header.getReceiverNumber();
            String receiverType = header.getReceiverType();
            String receiverVersion = header.getReceiverVersion();
            String approxPos = header.getApproxPos() != null ? header.getApproxPos().toString() : null;

            System.out.println("测站信息: " + markerName);
            System.out.println("观测者: " + observerName);
            System.out.println("机构: " + agencyName);

            // observation types
            Set<String> obsTypesSet = new LinkedHashSet<>();

            // 按历元和卫星组织数据
            List<ObsFileInfo.EpochObservation> epochList = new ArrayList<>();

            System.out.println("开始提取观测数据...");
            List<ObservationDataSet> dataSets = obs.getObservationDataSets();
            System.out.println("找到 " + dataSets.size() + " 个观测数据集");

            // 限制处理的数据集数量，避免数据过大（可按需改回全部）
            int maxDataSets = 100; // 只处理前100个数据集
            int processedCount = 0;

            for (ObservationDataSet ds : dataSets) {
                if (processedCount >= maxDataSets) {
                    break; // 达到限制数量，停止处理
                }

                processedCount++;

                // 卫星信息
                SatInSystem sat = ds.getSatellite();
                String satId = sat.getSystem().name() + "-" + String.format("%02d", sat.getPRN());

                // 历元时间
                String epochTime = ds.getDate().toString();

                // 每颗卫星包含的观测量
                List<ObsFileInfo.SatObservation> satObservations = new ArrayList<>();
                List<ObservationData> odList = ds.getObservationData();
                List<ObsFileInfo.ObservationValue> values = new ArrayList<>();

                for (ObservationData od : odList) {
                    String typeName = od.getObservationType().getName();
                    obsTypesSet.add(typeName);
                    Double value = Double.isNaN(od.getValue()) ? null : od.getValue();
                    Integer lossOfLock = od.getLossOfLockIndicator();
                    Integer ss = null; // orekit 的 SNR 字段名/可用性随版本不同
                    values.add(new ObsFileInfo.ObservationValue(typeName, value, lossOfLock, ss));
                }

                satObservations.add(new ObsFileInfo.SatObservation(satId, values));
                epochList.add(new ObsFileInfo.EpochObservation(epochTime, satObservations));
            }

            System.out.println("处理了 " + processedCount + " 个观测数据集（总共 " + dataSets.size() + " 个）");
            System.out.println("观测类型: " + obsTypesSet);

            // 构造 DTO 返回
            ObsFileInfo result = new ObsFileInfo(
                    markerName,
                    observerName,
                    agencyName,
                    receiverNumber,
                    receiverType,
                    receiverVersion,
                    approxPos,
                    new ArrayList<>(obsTypesSet),
                    epochList
            );

            System.out.println("=== 观测文件解析完成，返回 " + processedCount + " 个历元 ===");
            return result;

        } catch (Exception e) {
            System.err.println("=== 观测文件解析失败 ===");
            System.err.println("错误信息: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }

    /**
     * 上传并解析导航文件 (.nav) - 支持 GPS(legacy)、其它系统用反射兼容提取
     */
    @PostMapping("/uploadNav")
    public NavFileInfo uploadNavFile(@RequestParam("file") MultipartFile file) throws Exception {
        File tempFile = File.createTempFile("rinex-", ".nav");
        file.transferTo(tempFile);

        RinexNavigation nav = rinexNavigationService.parseNavFile(tempFile);
        RinexNavigationHeader header = nav.getHeader();

        // 获取头信息
        String program = "RINEX " + String.format("%.2f", header.getFormatVersion());
        String runBy = "Unknown";
        String creationDate = header.getCreationDate() != null ? header.getCreationDate().toString() : null;
        String fileType = "NAVIGATION";

        List<NavFileInfo.EphemerisData> ephList = new ArrayList<>();

        try {
            System.out.println("=== 开始提取导航数据 ===");

            // 1) 尝试读取 GPS 传统（legacy）消息集合（按 Orekit 提供的 getter）
            try {
                // 注意：getGPSLegacyNavigationMessages() 返回 Map<String, List<GPSLegacyNavigationMessage>>
                Map<String, List<GPSLegacyNavigationMessage>> gpsMap = nav.getGPSLegacyNavigationMessages();
                System.out.println("处理 GPS 传统导航消息，卫星数量: " + gpsMap.size());
                processGPSNavigationData(gpsMap, ephList);
            } catch (NoSuchMethodError | Exception e) {
                System.err.println("处理 GPS 传统导航消息失败或不可用: " + e.getMessage());
            }

            // 2) 处理其他导航系统（通过反射调用可能存在的 getter 方法，兼容多系统）
            processOtherNavigationSystems(nav, ephList);

        } catch (Exception ex) {
            System.err.println("导航文件解析过程出错: " + ex.getMessage());
            ex.printStackTrace();
        }

        // 创建返回结果消息
        String finalMessage = String.format("导航文件解析完成。成功提取 %d 条星历数据（覆盖 %d 颗不同卫星）。",
                ephList.size(), countUniqueSatellites(ephList));

        return new NavFileInfo(program, runBy, creationDate, fileType, ephList, finalMessage);
    }

    /**
     * 处理 GPS 导航数据 - 使用具体类型
     */
    private void processGPSNavigationData(
            Map<String, List<GPSLegacyNavigationMessage>> gpsMap,
            List<NavFileInfo.EphemerisData> ephList) {

        for (Map.Entry<String, List<GPSLegacyNavigationMessage>> entry : gpsMap.entrySet()) {
            String satId = entry.getKey();
            List<GPSLegacyNavigationMessage> messages = entry.getValue();

            System.out.println("卫星 " + satId + " 有 " + messages.size() + " 个星历数据");

            for (GPSLegacyNavigationMessage message : messages) {
                try {
                    Map<String, Object> params = extractGPSOrbitParameters(message);
                    String epoch = extractEpochFromMessage(message);

                    ephList.add(new NavFileInfo.EphemerisData(satId, epoch, params));

                } catch (Exception e) {
                    System.err.println("处理卫星 " + satId + " 的星历数据时出错: " + e.getMessage());
                }
            }
        }
    }

    /**
     * 提取 GPS 轨道参数 - 使用具体类型（GPSLegacyNavigationMessage）的方法
     */
    private Map<String, Object> extractGPSOrbitParameters(GPSLegacyNavigationMessage orbitMessage) {
        Map<String, Object> params = new LinkedHashMap<>();

        params.put("toc", orbitMessage.getDate() != null ? orbitMessage.getDate().toString() : "N/A");
        params.put("af0", orbitMessage.getAf0());
        params.put("af1", orbitMessage.getAf1());
        params.put("af2", orbitMessage.getAf2());
        params.put("iode", orbitMessage.getIODE());
        params.put("iodc", orbitMessage.getIODC());
        params.put("crs", orbitMessage.getCrs());
        params.put("crc", orbitMessage.getCrc());
        params.put("cuc", orbitMessage.getCuc());
        params.put("cus", orbitMessage.getCus());
        params.put("cic", orbitMessage.getCic());
        params.put("cis", orbitMessage.getCis());
        params.put("m0", orbitMessage.getM0());
        params.put("e", orbitMessage.getE());
        params.put("sqrtA", orbitMessage.getSqrtA());
        params.put("i0", orbitMessage.getI0());
        params.put("omega0", orbitMessage.getOmega0());
        params.put("omega", orbitMessage.getPa());   // ✅ argument of perigee
        // ✅ 替换原 getOmega()
        params.put("omegaDot", orbitMessage.getOmegaDot());
        params.put("idot", orbitMessage.getIDot());
        params.put("week", orbitMessage.getWeek());               // ✅ 替换原 getGpsWeek()
        params.put("toe", orbitMessage.getTime());
        params.put("svAccuracy", orbitMessage.getSvAccuracy());
        params.put("svHealth", orbitMessage.getSvHealth());
        params.put("tgd", orbitMessage.getTGD());
        params.put("transmissionTime", orbitMessage.getTransmissionTime()); // ✅ 替换原 getTransmitTime()
        params.put("fitInterval", orbitMessage.getFitInterval());

        // deltaN 在 13.1.1 里没有，建议不用；如果一定要，可以手工计算：
        // params.put("meanMotion", orbitMessage.getMeanMotion());

        return params;
    }


    /**
     * 从消息中提取时间 - 使用具体类型
     */
    private String extractEpochFromMessage(Object message) {
        try {
            // message 很可能实现 TimeStamped
            if (message instanceof TimeStamped ts && ts.getDate() != null) {
                return ts.getDate().toString();
            }
            // 反射尝试 getDate / getToc / getTime
            String[] timeMethods = {"getDate", "getToc", "getTime", "getEpoch"};
            for (String m : timeMethods) {
                try {
                    java.lang.reflect.Method method = message.getClass().getMethod(m);
                    Object res = method.invoke(message);
                    if (res != null) {
                        return res.toString();
                    }
                } catch (NoSuchMethodException ignore) {
                }
            }
        } catch (Exception e) {
            System.err.println("提取时间时出错: " + e.getMessage());
        }
        return "Unknown";
    }

    /**
     * 处理其他导航系统的数据 - 使用反射处理不同类型（兼容 Galileo/GLONASS/BeiDou 等）
     */
    private void processOtherNavigationSystems(RinexNavigation nav, List<NavFileInfo.EphemerisData> ephList) {
        // 这些方法在不同 Orekit 构建中可能存在或不存在，使用反射安全调用
        String[] otherMethods = new String[] {
                "getGalileoNavigationMessages",
                "getGlonassNavigationMessages",
                "getBeidouLegacyNavigationMessages",
                "getBeidouCivilianNavigationMessages",
                "getQZSSLegacyNavigationMessages",
                "getQZSSCivilianNavigationMessages",
                "getSBASNavigationMessages"
        };

        for (String methodName : otherMethods) {
            try {
                java.lang.reflect.Method method = nav.getClass().getMethod(methodName);
                Object result = method.invoke(nav);
                if (result instanceof Map) {
                    Map<?, ?> systemMap = (Map<?, ?>) result;
                    if (!systemMap.isEmpty()) {
                        System.out.println("发现 " + methodName + " 数据，卫星数量: " + systemMap.size());
                        processGenericNavigationData(systemMap, ephList, methodName);
                    }
                }
            } catch (NoSuchMethodException nsme) {
                // 忽略：该 getter 在当前 Orekit 版本上不存在
            } catch (Exception e) {
                System.err.println("调用 " + methodName + " 失败: " + e.getMessage());
            }
        }
    }

    /**
     * 处理通用导航数据 - 使用原始类型避免泛型问题
     */
    private void processGenericNavigationData(Map<?, ?> navMap, List<NavFileInfo.EphemerisData> ephList, String systemName) {
        for (Map.Entry<?, ?> entry : navMap.entrySet()) {
            String satKey = String.valueOf(entry.getKey());
            String satId = systemName + "-" + satKey;
            Object value = entry.getValue();
            if (value instanceof List) {
                List<?> messages = (List<?>) value;
                for (Object message : messages) {
                    try {
                        Map<String, Object> params = extractGenericParameters(message);
                        String epoch = extractGenericEpoch(message);
                        ephList.add(new NavFileInfo.EphemerisData(satId, epoch, params));
                    } catch (Exception e) {
                        System.err.println("处理卫星 " + satId + " 的星历数据时出错: " + e.getMessage());
                    }
                }
            }
        }
    }

    /**
     * 提取通用参数 - 使用反射尝试一些常用 getter
     */
    private Map<String, Object> extractGenericParameters(Object message) {
        Map<String, Object> params = new LinkedHashMap<>();
        try {
            String[] simpleMethods = {"getDate", "getToc", "getTime", "getEpoch", "getAf0", "getAf1", "getAf2", "getSqrtA", "getE", "getI0", "getOmega0", "getPerigeeArgument", "getM0"};
            for (String m : simpleMethods) {
                try {
                    java.lang.reflect.Method method = message.getClass().getMethod(m);
                    Object res = method.invoke(message);
                    if (res != null) {
                        String name = m.startsWith("get") ? Character.toLowerCase(m.charAt(3)) + m.substring(4) : m;
                        params.put(name, res.toString());
                    }
                } catch (NoSuchMethodException ignore) {
                }
            }
            params.put("dataType", message.getClass().getSimpleName());
        } catch (Exception e) {
            System.err.println("提取通用参数时出错: " + e.getMessage());
        }
        return params;
    }

    /**
     * 提取通用时间 - 使用反射或 TimeStamped
     */
    private String extractGenericEpoch(Object message) {
        try {
            if (message instanceof TimeStamped ts && ts.getDate() != null) {
                return ts.getDate().toString();
            }
            String[] timeMethods = {"getDate", "getToc", "getTime", "getEpoch"};
            for (String m : timeMethods) {
                try {
                    java.lang.reflect.Method method = message.getClass().getMethod(m);
                    Object res = method.invoke(message);
                    if (res != null) {
                        return res.toString();
                    }
                } catch (NoSuchMethodException ignore) {
                }
            }
        } catch (Exception e) {
            System.err.println("提取通用时间时出错: " + e.getMessage());
        }
        return "Unknown";
    }

    /**
     * 安全 put：避免方法不存在导致异常
     */
    private void safePut(Map<String, Object> map, String key, ThrowingSupplier supplier) {
        try {
            Object v = supplier.get();
            map.put(key, v);
        } catch (Throwable t) {
            // 忽略单个字段失败
        }
    }

    @FunctionalInterface
    private interface ThrowingSupplier {
        Object get() throws Throwable;
    }

    /**
     * 计算唯一卫星数量
     */
    private int countUniqueSatellites(List<NavFileInfo.EphemerisData> ephList) {
        if (ephList == null || ephList.isEmpty()) {
            return 0;
        }
        return (int) ephList.stream()
                .map(eph -> eph.satelliteId)
                .distinct()
                .count();
    }
}

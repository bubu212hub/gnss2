package com.example.gnss;

import com.example.gnss.algorithms.CycleSlipDetector;
import com.example.gnss.dto.*;
import com.example.gnss.service.RinexNavigationService;
import com.example.gnss.service.RinexObservationService;
import org.orekit.files.rinex.observation.*;
import org.orekit.files.rinex.navigation.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.lang.reflect.Method;
import java.util.*;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/gnss")
@CrossOrigin(origins = "*")
public class GnssController {

    @Autowired private RinexObservationService rinexObservationService;
    @Autowired private RinexNavigationService rinexNavigationService;

    // ========================================
    // 1. 观测文件原始解析
    // ========================================
    @PostMapping("/uploadObs")
    public ObsFileInfo uploadObsFile(@RequestParam("file") MultipartFile file) throws Exception {
        File tempFile = File.createTempFile("rinex-", ".obs");
        file.transferTo(tempFile);
        try {
            RinexObservation rinexObs = rinexObservationService.parseObsFile(tempFile);
            return parseRinexObsToDto(rinexObs);
        } finally {
            tempFile.delete();
        }
    }

    // ========================================
    // 2. 导航文件解析（Orekit 13.x 完全兼容）
    // ========================================
    @PostMapping("/uploadNav")
    public NavFileInfo uploadNavFile(@RequestParam("file") MultipartFile file) throws Exception {
        File tempFile = File.createTempFile("rinex-", ".nav");
        file.transferTo(tempFile);

        try {
            RinexNavigation nav = rinexNavigationService.parseNavFile(tempFile);
            RinexNavigationHeader header = nav.getHeader();

            List<NavFileInfo.EphemerisData> ephList = new ArrayList<>();

            // 反射获取所有 *NavigationMessages() 方法
            for (Method m : nav.getClass().getMethods()) {
                if (m.getName().contains("NavigationMessages") && m.getParameterCount() == 0) {
                    try {
                        Object result = m.invoke(nav);
                        if (result instanceof Map<?, ?> map && !map.isEmpty()) {
                            String prefix = m.getName().contains("Gps") ? "G" :
                                    m.getName().contains("Glonass") ? "R" :
                                            m.getName().contains("Galileo") ? "E" :
                                                    m.getName().contains("Beidou") ? "C" : "O";

                            // 修复你截图的报错：正确遍历 Map.Entry
                            for (Object entryObj : map.entrySet()) {
                                @SuppressWarnings("unchecked")
                                Map.Entry<String, List<Object>> entry = (Map.Entry<String, List<Object>>) entryObj;

                                String prn = String.format("%02d", Integer.parseInt(entry.getKey()));
                                List<Object> messages = entry.getValue();

                                for (Object msg : messages) {
                                    Map<String, Object> params = new LinkedHashMap<>();

                                    // 提取常见参数（反射安全调用）
                                    try { params.put("toc", invokeMethod(msg, "getToc").toString()); }
                                    catch (Exception ignored) { params.put("toc", "Unknown"); }
                                    try { params.put("af0", invokeMethod(msg, "getAf0")); }
                                    catch (Exception ignored) {}
                                    try { params.put("af1", invokeMethod(msg, "getAf1")); }
                                    catch (Exception ignored) {}
                                    try { params.put("sqrtA", invokeMethod(msg, "getSqrtA")); }
                                    catch (Exception ignored) {}

                                    ephList.add(new NavFileInfo.EphemerisData(
                                            prefix + prn,
                                            (String) params.getOrDefault("toc", "Unknown"),
                                            params
                                    ));
                                }
                            }
                        }
                    } catch (Exception ignored) {
                        // 某个系统没数据很正常，忽略
                    }
                }
            }

            String version = "3.04";
            try {
                Method verMethod = header.getClass().getMethod("getFormatVersion");
                version = String.format("%.2f", (Double) verMethod.invoke(header));
            } catch (Exception ignored) {}

            String creation = "Unknown";
            try {
                creation = header.getCreationDate() != null ? header.getCreationDate().toString() : "Unknown";
            } catch (Exception ignored) {}

            return new NavFileInfo(
                    "RINEX " + version,
                    "GNSS System",
                    creation,
                    "NAV",
                    ephList,
                    "成功解析 " + ephList.size() + " 条星历"
            );

        } finally {
            tempFile.delete();
        }
    }

    // 安全反射调用方法
    private Object invokeMethod(Object obj, String methodName) {
        try {
            Method m = obj.getClass().getMethod(methodName);
            return m.invoke(obj);
        } catch (Exception e) {
            return null;
        }
    }

    // ========================================
    // 3. 周跳检测 + 可视化（终极完美版）
    // ========================================
    @PostMapping("/detectCycleSlip")
    public ResponseEntity<?> detectCycleSlip(@RequestParam("file") MultipartFile file) throws Exception {
        File tempFile = File.createTempFile("rinex-", ".obs");
        file.transferTo(tempFile);

        try {
            RinexObservation rinexObs = rinexObservationService.parseObsFile(tempFile);
            ObsFileInfo obsFile = parseRinexObsToDto(rinexObs);

            List<String> obsTypes = Optional.ofNullable(obsFile.getObservationTypes())
                    .orElse(Collections.emptyList());

            System.out.println("检测到观测类型: " + obsTypes);

            boolean hasL1 = obsTypes.stream().anyMatch(t -> t.contains("L1"));
            boolean hasL2 = obsTypes.stream().anyMatch(t -> t.contains("L2"));
            boolean hasCode = obsTypes.stream().anyMatch(t -> t.startsWith("C") || t.startsWith("P"));

            if (!(hasL1 && hasL2 && hasCode)) {
                return ResponseEntity.badRequest()
                        .body(Map.of("error", "缺少必需观测值（需 L1/L2 + 码观测 C/P），当前类型: " + obsTypes));
            }

            CycleSlipResult result = CycleSlipDetector.detectAndRepair(obsFile);

            final List<ObsFileInfo.EpochObservation> epochs = Optional.ofNullable(obsFile.getEpochs())
                    .orElse(Collections.emptyList());

            Map<String, List<String>> slipTimesMap = new HashMap<>();
            for (Map.Entry<String, List<Integer>> entry : result.getSlipEpochs().entrySet()) {
                String satId = entry.getKey();
                List<String> times = entry.getValue().stream()
                        .filter(idx -> idx >= 0 && idx < epochs.size())
                        .map(idx -> Optional.ofNullable(epochs.get(idx).getEpochTime()).orElse(""))
                        .collect(Collectors.toList());
                slipTimesMap.put(satId, times);
            }

            Map<String, List<Object>> gfSeries = new HashMap<>();
            Map<String, List<Object>> mwSeries = new HashMap<>();

            result.getGfSeries().forEach((sat, list) ->
                    gfSeries.put(sat, list.stream()
                            .map(v -> v == null ? null : (Object) v)
                            .collect(Collectors.toList())));

            result.getMwSeries().forEach((sat, list) ->
                    mwSeries.put(sat, list.stream()
                            .map(v -> v == null ? null : (Object) v)
                            .collect(Collectors.toList())));

            Map<String, Object> response = new HashMap<>();
            response.put("gfSeries", gfSeries);
            response.put("mwSeries", mwSeries);
            response.put("slipTimes", slipTimesMap);
            response.put("epochTimes", epochs.stream()
                    .map(e -> Optional.ofNullable(e.getEpochTime()).orElse(""))
                    .collect(Collectors.toList()));
            response.put("totalSlips", slipTimesMap.values().stream().mapToInt(List::size).sum());

            return ResponseEntity.ok(response);

        } catch (Exception e) {
            e.printStackTrace();
            return ResponseEntity.status(500).body(Map.of("error", "服务器错误: " + e.getMessage()));
        } finally {
            tempFile.delete();
        }
    }

    // ========================================
    // 私有工具：RINEX → ObsFileInfo（供 uploadObs 和 detectCycleSlip 复用）
    // ========================================
    private ObsFileInfo parseRinexObsToDto(RinexObservation rinexObs) {
        RinexObservationHeader header = rinexObs.getHeader();

        ObsFileInfo dto = new ObsFileInfo();
        dto.setMarkerName(header.getMarkerName());
        dto.setObserverName(header.getObserverName());
        dto.setAgencyName(header.getAgencyName());
        dto.setReceiverType(header.getReceiverType());
        dto.setReceiverVersion(header.getReceiverVersion());
        dto.setApproxPos(null);

        Set<String> obsTypesSet = new LinkedHashSet<>();
        List<ObsFileInfo.EpochObservation> epochList = new ArrayList<>();

        for (ObservationDataSet ds : rinexObs.getObservationDataSets()) {
            if (ds.getSatellite() == null) continue;

            String epochTime = ds.getDate().toString();
            String sys = switch (ds.getSatellite().getSystem()) {
                case GPS -> "G";
                case GLONASS -> "R";
                case GALILEO -> "E";
                case BEIDOU -> "C";
                default -> "O";
            };
            String satId = sys + String.format("%02d", ds.getSatellite().getPRN());

            ObsFileInfo.EpochObservation epochObs = epochList.stream()
                    .filter(e -> Objects.equals(e.getEpochTime(), epochTime))
                    .findFirst()
                    .orElseGet(() -> {
                        ObsFileInfo.EpochObservation e = new ObsFileInfo.EpochObservation();
                        e.setEpochTime(epochTime);
                        e.setSatellites(new ArrayList<>());
                        epochList.add(e);
                        return e;
                    });

            List<ObsFileInfo.ObservationValue> values = new ArrayList<>();
            for (ObservationData od : ds.getObservationData()) {
                String type = od.getObservationType().toString();
                obsTypesSet.add(type);
                values.add(new ObsFileInfo.ObservationValue(type, od.getValue(), od.getLossOfLockIndicator(), null));
            }
            epochObs.getSatellites().add(new ObsFileInfo.SatObservation(satId, values));
        }

        dto.setObservationTypes(new ArrayList<>(obsTypesSet));
        dto.setEpochs(epochList);
        return dto;
    }
}
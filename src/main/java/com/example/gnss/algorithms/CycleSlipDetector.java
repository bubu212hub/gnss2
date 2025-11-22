package com.example.gnss.algorithms;

import com.example.gnss.dto.ObsFileInfo;
import com.example.gnss.dto.CycleSlipResult;
import java.util.*;

public class CycleSlipDetector {

    private static final double LAMBDA1 = 0.1902936727984; // L1波长 (米)
    private static final double LAMBDA2 = 0.2442102134246; // L2波长 (米)
    private static final double DEFAULT_GF_THRESHOLD = 0.02; // GF组合阈值 (米)
    private static final double DEFAULT_MW_THRESHOLD = 0.3;  // MW组合阈值 (周)

    /**
     * 周跳检测主方法
     */
    public static Map<String, List<String>> detectCycleSlip(ObsFileInfo obsFile) {
        try {
            CycleSlipResult result = detectAndRepair(obsFile);

            // 转换为前端需要的格式
            Map<String, List<String>> slipMap = new HashMap<>();
            for (Map.Entry<String, List<Integer>> entry : result.getSlipEpochs().entrySet()) {
                List<String> slipTimes = new ArrayList<>();
                List<ObsFileInfo.EpochObservation> epochs = obsFile.getEpochs();

                for (Integer epochIndex : entry.getValue()) {
                    if (epochIndex < epochs.size()) {
                        slipTimes.add(epochs.get(epochIndex).getEpochTime());
                    }
                }
                slipMap.put(entry.getKey(), slipTimes);
            }

            return slipMap;
        } catch (Exception e) {
            // 记录错误日志
            System.err.println("周跳检测过程中出现错误: " + e.getMessage());
            e.printStackTrace();
            throw new RuntimeException("周跳检测失败: " + e.getMessage(), e);
        }
    }

    /**
     * 完整的周跳检测与修复方法
     */
    public static CycleSlipResult detectAndRepair(ObsFileInfo obsData) {
        Map<String, List<Double>> gfSeries = new HashMap<>();
        Map<String, List<Double>> mwSeries = new HashMap<>();
        Map<String, List<Integer>> slipEpochs = new HashMap<>();
        Map<String, List<Double>> repairedGF = new HashMap<>();
        Map<String, List<Double>> repairedMW = new HashMap<>();

        // 检查观测数据是否为空
        if (obsData == null || obsData.getEpochs() == null || obsData.getEpochs().isEmpty()) {
            return new CycleSlipResult(gfSeries, mwSeries, slipEpochs, repairedGF, repairedMW,
                    "错误: 观测数据为空");
        }

        List<ObsFileInfo.EpochObservation> epochs = obsData.getEpochs();

        for (String satId : extractSatellites(epochs)) {
            List<Double> gfList = new ArrayList<>();
            List<Double> mwList = new ArrayList<>();
            List<Integer> slips = new ArrayList<>();

            // 1️⃣ 自动检测：计算GF和MW组合
            for (int i = 0; i < epochs.size(); i++) {
                ObsFileInfo.EpochObservation epoch = epochs.get(i);
                Optional<ObsFileInfo.SatObservation> satObsOpt = epoch.getSatellites().stream()
                        .filter(s -> satId.equals(s.getSatelliteId()))
                        .findFirst();

                if (satObsOpt.isEmpty()) {
                    gfList.add(null);
                    mwList.add(null);
                    continue;
                }

                ObsFileInfo.SatObservation satObs = satObsOpt.get();

                // 安全获取观测值，避免空指针
                Double L1 = getObsValue(satObs, "L1");
                Double L2 = getObsValue(satObs, "L2");
                Double P1 = getObsValue(satObs, "C1");
                Double P2 = getObsValue(satObs, "C2");

                // 检查必需的观测值是否齐全
                if (L1 == null || L2 == null || P1 == null || P2 == null) {
                    gfList.add(null);
                    mwList.add(null);
                    continue;
                }

                try {
                    // GF组合 (几何自由组合)
                    double GF = LAMBDA1 * L1 - LAMBDA2 * L2;

                    // MW组合 (宽巷组合)
                    double MW = (L1 * LAMBDA1 - L2 * LAMBDA2 - (P1 - P2)) / (LAMBDA1 - LAMBDA2);

                    gfList.add(GF);
                    mwList.add(MW);

                    // 2️⃣ 自适应阈值检测
                    if (i > 1) {
                        Double prevGF = gfList.get(i - 1);
                        Double prevMW = mwList.get(i - 1);
                        if (prevGF == null || prevMW == null) continue;

                        double dGF = Math.abs(GF - prevGF);
                        double dMW = Math.abs(MW - prevMW);

                        // 自适应阈值
                        double gfThreshold = adaptiveThreshold(gfList, DEFAULT_GF_THRESHOLD);
                        double mwThreshold = adaptiveThreshold(mwList, DEFAULT_MW_THRESHOLD);

                        // 3️⃣ 结果标注：检测到周跳
                        if (dGF > gfThreshold || dMW > mwThreshold) {
                            slips.add(i);
                        }
                    }
                } catch (Exception e) {
                    // 处理计算过程中的异常
                    System.err.println("计算卫星 " + satId + " 第 " + i + " 个历元的GF/MW组合时出错: " + e.getMessage());
                    gfList.add(null);
                    mwList.add(null);
                }
            }

            gfSeries.put(satId, gfList);
            mwSeries.put(satId, mwList);
            slipEpochs.put(satId, slips);

            // 4️⃣ 自动修复
            repairedGF.put(satId, repairSeries(gfList, slips));
            repairedMW.put(satId, repairSeries(mwList, slips));
        }

        String msg = "周跳检测完成：共检测 " + slipEpochs.values().stream().mapToInt(List::size).sum() + " 个周跳。";
        return new CycleSlipResult(gfSeries, mwSeries, slipEpochs, repairedGF, repairedMW, msg);
    }

    /**
     * 提取所有卫星ID
     */
    private static Set<String> extractSatellites(List<ObsFileInfo.EpochObservation> epochs) {
        Set<String> sats = new HashSet<>();
        if (epochs == null) return sats;

        for (ObsFileInfo.EpochObservation e : epochs) {
            if (e != null && e.getSatellites() != null) {
                e.getSatellites().forEach(s -> {
                    if (s != null && s.getSatelliteId() != null) {
                        sats.add(s.getSatelliteId());
                    }
                });
            }
        }
        return sats;
    }

    /**
     * 安全获取观测值 - 修复空指针问题
     */
    private static Double getObsValue(ObsFileInfo.SatObservation sat, String type) {
        if (sat == null || sat.getObservations() == null) {
            return null;
        }

        try {
            Optional<ObsFileInfo.ObservationValue> obsOpt = sat.getObservations().stream()
                    .filter(o -> o != null && type.equals(o.getType()))
                    .findFirst();

            return obsOpt.map(ObsFileInfo.ObservationValue::getValue).orElse(null);
        } catch (Exception e) {
            System.err.println("获取观测值 " + type + " 时出错: " + e.getMessage());
            return null;
        }
    }

    /**
     * 自适应阈值计算
     */
    private static double adaptiveThreshold(List<Double> list, double baseThreshold) {
        // 使用滑动窗口计算标准差
        List<Double> validValues = new ArrayList<>();
        for (Double val : list) {
            if (val != null) validValues.add(val);
        }

        int window = Math.min(validValues.size(), 10);
        if (window < 2) return baseThreshold;

        List<Double> sub = validValues.subList(Math.max(0, validValues.size() - window), validValues.size());
        double mean = sub.stream().mapToDouble(d -> d).average().orElse(0);
        double std = Math.sqrt(sub.stream()
                .mapToDouble(d -> Math.pow(d - mean, 2))
                .sum() / window);

        return baseThreshold + 3 * std; // 3倍标准差作为阈值
    }

    /**
     * 4️⃣ 自动修复：使用前后插值法
     */
    private static List<Double> repairSeries(List<Double> data, List<Integer> slips) {
        List<Double> repaired = new ArrayList<>(data);

        for (int slipIndex : slips) {
            if (slipIndex <= 0 || slipIndex >= data.size() - 1) continue;

            // 寻找前一个有效值
            Double before = null;
            for (int i = slipIndex - 1; i >= 0; i--) {
                if (data.get(i) != null) {
                    before = data.get(i);
                    break;
                }
            }

            // 寻找后一个有效值
            Double after = null;
            for (int i = slipIndex + 1; i < data.size(); i++) {
                if (data.get(i) != null) {
                    after = data.get(i);
                    break;
                }
            }

            // 线性插值修复
            if (before != null && after != null) {
                repaired.set(slipIndex, (before + after) / 2.0);
            }
        }
        return repaired;
    }
}
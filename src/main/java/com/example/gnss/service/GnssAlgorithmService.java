package com.example.gnss.service;

import com.example.gnss.dto.ObsFileInfo;
import org.springframework.stereotype.Service;
import java.util.*;

@Service
public class GnssAlgorithmService {

    /**
     * 载波相位平滑伪距 (Hatch Filter)
     * @param obsData 原始观测数据
     * @param slipData 周跳检测结果 (Map<SatID, List<EpochIndex>>)
     * @param windowSize 平滑窗口大小 (例如 100 历元)
     */
    public Map<String, List<Double>> smoothPseudoranges(ObsFileInfo obsData, Map<String, List<Integer>> slipData, int windowSize) {
        Map<String, List<Double>> smoothedMap = new HashMap<>();

        // 提取所有卫星
        Set<String> satellites = new HashSet<>();
        obsData.getEpochs().forEach(e -> e.getSatellites().forEach(s -> satellites.add(s.getSatelliteId())));

        for (String satId : satellites) {
            List<Double> C1 = extractSeries(obsData, satId, "C1"); // 需实现辅助提取方法
            List<Double> L1 = extractSeries(obsData, satId, "L1");
            List<Integer> slips = slipData.getOrDefault(satId, Collections.emptyList());

            if (C1.size() != L1.size()) continue;

            List<Double> smoothed = new ArrayList<>();
            double prevSmooth = 0.0;
            double prevL1 = 0.0;
            int k = 0; // 当前平滑历元计数

            for (int i = 0; i < C1.size(); i++) {
                Double P = C1.get(i);
                Double L = L1.get(i);

                // 检查是否发生周跳 (Ambiguity Reset)
                boolean isSlip = slips.contains(i);

                if (P == null || L == null || isSlip) {
                    // 遇到数据缺失或周跳，重置滤波器
                    if (P != null) {
                        smoothed.add(P); // 重置时刻，平滑值 = 原始观测值
                        prevSmooth = P;
                        prevL1 = L;
                        k = 1;
                    } else {
                        smoothed.add(null);
                        k = 0;
                    }
                } else {
                    // Hatch 滤波公式
                    k++;
                    // 动态权重：随着连续无周跳历元增加，相位权重增加
                    double alpha = 1.0 / Math.min(k, windowSize);

                    // P_smooth = α * P_raw + (1-α) * (P_prev + (L_curr - L_prev))
                    double pSmooth = alpha * P + (1.0 - alpha) * (prevSmooth + (L - prevL1));

                    smoothed.add(pSmooth);
                    prevSmooth = pSmooth;
                    prevL1 = L;
                }
            }
            smoothedMap.put(satId, smoothed);
        }
        return smoothedMap;
    }

    // 辅助：从 ObsFileInfo 提取特定观测值序列
    private List<Double> extractSeries(ObsFileInfo dto, String satId, String type) {
        List<Double> series = new ArrayList<>();
        for (ObsFileInfo.EpochObservation epoch : dto.getEpochs()) {
            Optional<ObsFileInfo.SatObservation> sat = epoch.getSatellites().stream()
                    .filter(s -> s.getSatelliteId().equals(satId)).findFirst();
            if (sat.isPresent()) {
                Optional<ObsFileInfo.ObservationValue> val = sat.get().getObservations().stream()
                        .filter(v -> v.getType().startsWith(type)).findFirst(); // 简单匹配 C1/L1
                series.add(val.map(ObsFileInfo.ObservationValue::getValue).orElse(null));
            } else {
                series.add(null);
            }
        }
        return series;
    }
}
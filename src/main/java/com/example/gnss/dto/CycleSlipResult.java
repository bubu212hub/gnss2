package com.example.gnss.dto;

import java.util.List;
import java.util.Map;

public class CycleSlipResult {
    private Map<String, List<Double>> gfSeries;    // 几何自由组合
    private Map<String, List<Double>> mwSeries;    // MW 组合
    private Map<String, List<Integer>> slipEpochs; // 周跳历元索引
    private Map<String, List<Double>> repairedGF;  // 修复后的GF
    private Map<String, List<Double>> repairedMW;  // 修复后的MW
    private String message;

    public CycleSlipResult() {}

    public CycleSlipResult(Map<String, List<Double>> gfSeries,
                           Map<String, List<Double>> mwSeries,
                           Map<String, List<Integer>> slipEpochs,
                           Map<String, List<Double>> repairedGF,
                           Map<String, List<Double>> repairedMW,
                           String message) {
        this.gfSeries = gfSeries;
        this.mwSeries = mwSeries;
        this.slipEpochs = slipEpochs;
        this.repairedGF = repairedGF;
        this.repairedMW = repairedMW;
        this.message = message;
    }

    public Map<String, List<Double>> getGfSeries() { return gfSeries; }
    public Map<String, List<Double>> getMwSeries() { return mwSeries; }
    public Map<String, List<Integer>> getSlipEpochs() { return slipEpochs; }
    public Map<String, List<Double>> getRepairedGF() { return repairedGF; }
    public Map<String, List<Double>> getRepairedMW() { return repairedMW; }
    public String getMessage() { return message; }

    public void setGfSeries(Map<String, List<Double>> gfSeries) { this.gfSeries = gfSeries; }
    public void setMwSeries(Map<String, List<Double>> mwSeries) { this.mwSeries = mwSeries; }
    public void setSlipEpochs(Map<String, List<Integer>> slipEpochs) { this.slipEpochs = slipEpochs; }
    public void setRepairedGF(Map<String, List<Double>> repairedGF) { this.repairedGF = repairedGF; }
    public void setRepairedMW(Map<String, List<Double>> repairedMW) { this.repairedMW = repairedMW; }
    public void setMessage(String message) { this.message = message; }
}

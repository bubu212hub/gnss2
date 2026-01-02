package com.example.gnss.dto;

import java.util.List;

public class SppResult {
    private List<SppEpoch> epochs;

    public SppResult() {}

    public SppResult(List<SppEpoch> epochs) {
        this.epochs = epochs;
    }

    public List<SppEpoch> getEpochs() {
        return epochs;
    }

    public void setEpochs(List<SppEpoch> epochs) {
        this.epochs = epochs;
    }

    // 内部静态类，代表每一个历元的解
    public static class SppEpoch {
        public String time;       // 历元时间字符串
        public double x;          // ECEF X 坐标 (米)
        public double y;          // ECEF Y 坐标 (米)
        public double z;          // ECEF Z 坐标 (米)
        public double clockError; // 接收机钟差 (米)

        public SppEpoch(String time, double x, double y, double z, double clockError) {
            this.time = time;
            this.x = x;
            this.y = y;
            this.z = z;
            this.clockError = clockError;
        }
    }
}
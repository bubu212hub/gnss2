package com.example.gnss.dto;

import java.util.List;
import java.util.Map;

public class NavFileInfo {
    public String program;
    public String runBy;
    public String creationDate;
    public String fileType;
    public List<EphemerisData> ephemerides;
    public String message; // 添加消息字段

    public NavFileInfo(String program, String runBy, String creationDate, String fileType, List<EphemerisData> ephemerides) {
        this.program = program;
        this.runBy = runBy;
        this.creationDate = creationDate;
        this.fileType = fileType;
        this.ephemerides = ephemerides;
        this.message = "导航文件解析完成"; // 默认消息
    }

    // 添加带消息的构造函数
    public NavFileInfo(String program, String runBy, String creationDate, String fileType,
                       List<EphemerisData> ephemerides, String message) {
        this.program = program;
        this.runBy = runBy;
        this.creationDate = creationDate;
        this.fileType = fileType;
        this.ephemerides = ephemerides;
        this.message = message;
    }

    public static class EphemerisData {
        public String satelliteId;
        public String epoch;
        public Map<String, Object> parameters;
        public EphemerisData(String satelliteId, String epoch, Map<String, Object> parameters) {
            this.satelliteId = satelliteId;
            this.epoch = epoch;
            this.parameters = parameters;
        }
    }
}
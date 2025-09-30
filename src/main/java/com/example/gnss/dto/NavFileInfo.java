package com.example.gnss.dto;

import java.util.List;
import java.util.Map;

public class NavFileInfo {
    public String program;
    public String runBy;
    public String creationDate;
    public String fileType;
    public List<EphemerisData> ephemerides;

    public NavFileInfo(String program, String runBy, String creationDate, String fileType, List<EphemerisData> ephemerides) {
        this.program = program;
        this.runBy = runBy;
        this.creationDate = creationDate;
        this.fileType = fileType;
        this.ephemerides = ephemerides;
    }

    public static class EphemerisData {
        public String satelliteId;
        public String epoch;
        public Map<String, Object> parameters; // 通用 key->value 存星历参数
        public EphemerisData(String satelliteId, String epoch, Map<String, Object> parameters) {
            this.satelliteId = satelliteId;
            this.epoch = epoch;
            this.parameters = parameters;
        }
    }
}

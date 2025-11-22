package com.example.gnss.dto;

import java.util.List;
import java.util.Map;

public class NavFileInfo {
    public String program;
    public String runBy;
    public String creationDate;
    public String fileType;
    public List<EphemerisData> ephemerides;
    public String message;  // 添加消息字段

    public NavFileInfo() {}

    public NavFileInfo(String program, String runBy, String creationDate, String fileType,
                       List<EphemerisData> ephemerides, String message) {
        this.program = program;
        this.runBy = runBy;
        this.creationDate = creationDate;
        this.fileType = fileType;
        this.ephemerides = ephemerides;
        this.message = message;
    }

    // Getter和Setter
    public String getProgram() { return program; }
    public void setProgram(String program) { this.program = program; }

    public String getRunBy() { return runBy; }
    public void setRunBy(String runBy) { this.runBy = runBy; }

    public String getCreationDate() { return creationDate; }
    public void setCreationDate(String creationDate) { this.creationDate = creationDate; }

    public String getFileType() { return fileType; }
    public void setFileType(String fileType) { this.fileType = fileType; }

    public List<EphemerisData> getEphemerides() { return ephemerides; }
    public void setEphemerides(List<EphemerisData> ephemerides) { this.ephemerides = ephemerides; }

    public String getMessage() { return message; }
    public void setMessage(String message) { this.message = message; }

    public static class EphemerisData {
        public String satelliteId;
        public String epoch;
        public Map<String, Object> parameters;

        public EphemerisData() {}

        public EphemerisData(String satelliteId, String epoch, Map<String, Object> parameters) {
            this.satelliteId = satelliteId;
            this.epoch = epoch;
            this.parameters = parameters;
        }

        // Getter和Setter
        public String getSatelliteId() { return satelliteId; }
        public void setSatelliteId(String satelliteId) { this.satelliteId = satelliteId; }

        public String getEpoch() { return epoch; }
        public void setEpoch(String epoch) { this.epoch = epoch; }

        public Map<String, Object> getParameters() { return parameters; }
        public void setParameters(Map<String, Object> parameters) { this.parameters = parameters; }
    }
}
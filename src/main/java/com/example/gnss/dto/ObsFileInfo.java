package com.example.gnss.dto;

import java.util.List;

public class ObsFileInfo {
    private String markerName;
    private String observerName;
    private String agencyName;
    private String receiverNumber;
    private String receiverType;
    private String receiverVersion;
    private String approxPos;
    private List<String> observationTypes;
    private List<EpochObservation> epochs;

    // 构造器
    public ObsFileInfo() {}

    public ObsFileInfo(String markerName, String observerName, String agencyName,
                       String receiverNumber, String receiverType, String receiverVersion,
                       String approxPos, List<String> observationTypes, List<EpochObservation> epochs) {
        this.markerName = markerName;
        this.observerName = observerName;
        this.agencyName = agencyName;
        this.receiverNumber = receiverNumber;
        this.receiverType = receiverType;
        this.receiverVersion = receiverVersion;
        this.approxPos = approxPos;
        this.observationTypes = observationTypes;
        this.epochs = epochs;
    }

    // Getter和Setter方法
    public String getMarkerName() { return markerName; }
    public void setMarkerName(String markerName) { this.markerName = markerName; }

    public String getObserverName() { return observerName; }
    public void setObserverName(String observerName) { this.observerName = observerName; }

    public String getAgencyName() { return agencyName; }
    public void setAgencyName(String agencyName) { this.agencyName = agencyName; }

    public String getReceiverNumber() { return receiverNumber; }
    public void setReceiverNumber(String receiverNumber) { this.receiverNumber = receiverNumber; }

    public String getReceiverType() { return receiverType; }
    public void setReceiverType(String receiverType) { this.receiverType = receiverType; }

    public String getReceiverVersion() { return receiverVersion; }
    public void setReceiverVersion(String receiverVersion) { this.receiverVersion = receiverVersion; }

    public String getApproxPos() { return approxPos; }
    public void setApproxPos(String approxPos) { this.approxPos = approxPos; }

    public List<String> getObservationTypes() { return observationTypes; }
    public void setObservationTypes(List<String> observationTypes) { this.observationTypes = observationTypes; }

    public List<EpochObservation> getEpochs() { return epochs; }
    public void setEpochs(List<EpochObservation> epochs) { this.epochs = epochs; }

    // 嵌套类保持不变...
    public static class EpochObservation {
        private String epochTime;
        private List<SatObservation> satellites;

        public EpochObservation() {}

        public EpochObservation(String epochTime, List<SatObservation> satellites) {
            this.epochTime = epochTime;
            this.satellites = satellites;
        }

        // Getter和Setter...
        public String getEpochTime() { return epochTime; }
        public void setEpochTime(String epochTime) { this.epochTime = epochTime; }
        public List<SatObservation> getSatellites() { return satellites; }
        public void setSatellites(List<SatObservation> satellites) { this.satellites = satellites; }
    }

    public static class SatObservation {
        private String satelliteId;
        private List<ObservationValue> observations;

        public SatObservation() {}

        public SatObservation(String satelliteId, List<ObservationValue> observations) {
            this.satelliteId = satelliteId;
            this.observations = observations;
        }

        // Getter和Setter...
        public String getSatelliteId() { return satelliteId; }
        public void setSatelliteId(String satelliteId) { this.satelliteId = satelliteId; }
        public List<ObservationValue> getObservations() { return observations; }
        public void setObservations(List<ObservationValue> observations) { this.observations = observations; }
    }

    public static class ObservationValue {
        private String type;
        private Double value;
        private Integer lossOfLock;
        private Integer signalStrength;

        public ObservationValue() {}

        public ObservationValue(String type, Double value, Integer lossOfLock, Integer signalStrength) {
            this.type = type;
            this.value = value;
            this.lossOfLock = lossOfLock;
            this.signalStrength = signalStrength;
        }

        // Getter和Setter...
        public String getType() { return type; }
        public void setType(String type) { this.type = type; }
        public Double getValue() { return value; }
        public void setValue(Double value) { this.value = value; }
        public Integer getLossOfLock() { return lossOfLock; }
        public void setLossOfLock(Integer lossOfLock) { this.lossOfLock = lossOfLock; }
        public Integer getSignalStrength() { return signalStrength; }
        public void setSignalStrength(Integer signalStrength) {
            this.signalStrength = signalStrength;
        }
// 移除 return 语句，因为 setter 方法通常不返回值
    }
}
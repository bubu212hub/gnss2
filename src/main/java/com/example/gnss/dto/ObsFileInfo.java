package com.example.gnss.dto;

import java.util.List;

public class ObsFileInfo {
    public String markerName;
    public String observerName;
    public String agencyName;
    public String receiverNumber;
    public String receiverType;
    public String receiverVersion;
    public String approxPos;
    public List<String> observationTypes;
    public List<EpochObservation> epochs;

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

    public static class EpochObservation {
        public String epochTime;
        public List<SatObservation> satellites;
        public EpochObservation(String epochTime, List<SatObservation> satellites) {
            this.epochTime = epochTime;
            this.satellites = satellites;
        }
    }

    public static class SatObservation {
        public String satelliteId;
        public List<ObservationValue> observations;
        public SatObservation(String satelliteId, List<ObservationValue> observations) {
            this.satelliteId = satelliteId;
            this.observations = observations;
        }
    }

    public static class ObservationValue {
        public String type;
        public Double value;
        public Integer lossOfLock;
        public Integer snr;
        public ObservationValue(String type, Double value, Integer lossOfLock, Integer snr) {
            this.type = type;
            this.value = value;
            this.lossOfLock = lossOfLock;
            this.snr = snr;
        }
    }
}

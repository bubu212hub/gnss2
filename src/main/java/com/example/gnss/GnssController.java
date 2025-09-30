package com.example.gnss;

import com.example.gnss.dto.NavFileInfo;
import com.example.gnss.dto.ObsFileInfo;
import com.example.gnss.service.RinexNavigationService;
import com.example.gnss.service.RinexObservationService;
import org.orekit.files.rinex.observation.ObservationData;
import org.orekit.files.rinex.observation.ObservationDataSet;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.files.rinex.observation.RinexObservationHeader;
import org.orekit.files.rinex.navigation.RinexNavigation;
import org.orekit.files.rinex.navigation.RinexNavigationHeader;
import org.orekit.gnss.SatInSystem;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.File;
import java.util.*;

/**
 * 控制器：解析 .obs 和 .nav 文件并返回 DTO（适合 JSON 渲染）
 */
@RestController
@RequestMapping("/gnss")
public class GnssController {

    @Autowired
    private RinexNavigationService rinexNavigationService;

    @Autowired
    private RinexObservationService rinexObservationService;

    /**
     * 上传并解析观测文件 (.obs)
     */
    @PostMapping("/uploadObs")
    public ObsFileInfo uploadObsFile(@RequestParam("file") MultipartFile file) throws Exception {
        System.out.println("=== 开始解析观测文件: " + file.getOriginalFilename() + " ===");

        try {
            // 临时写入磁盘
            File tempFile = File.createTempFile("rinex-", ".obs");
            file.transferTo(tempFile);
            System.out.println("临时文件创建成功: " + tempFile.getAbsolutePath());

            // 使用 service 解析出 RinexObservation
            System.out.println("开始调用 RinexObservationService 解析文件...");
            RinexObservation obs = rinexObservationService.parseObsFile(tempFile);
            System.out.println("文件解析成功，获取到 RinexObservation 对象");

            // 头部信息
            RinexObservationHeader header = obs.getHeader();
            System.out.println("获取到文件头信息");

            String markerName = header.getMarkerName();
            String observerName = header.getObserverName();
            String agencyName = header.getAgencyName();
            String receiverNumber = header.getReceiverNumber();
            String receiverType = header.getReceiverType();
            String receiverVersion = header.getReceiverVersion();
            String approxPos = header.getApproxPos() != null ? header.getApproxPos().toString() : null;

            System.out.println("测站信息: " + markerName);
            System.out.println("观测者: " + observerName);
            System.out.println("机构: " + agencyName);

            // observation types
            Set<String> obsTypesSet = new LinkedHashSet<>();

            // 按历元和卫星组织数据
            List<ObsFileInfo.EpochObservation> epochList = new ArrayList<>();

            System.out.println("开始提取观测数据...");
            List<ObservationDataSet> dataSets = obs.getObservationDataSets();
            System.out.println("找到 " + dataSets.size() + " 个观测数据集");

            // 限制处理的数据集数量，避免数据过大
            int maxDataSets = 100; // 只处理前100个数据集
            int processedCount = 0;

            for (ObservationDataSet ds : dataSets) {
                if (processedCount >= maxDataSets) {
                    break; // 达到限制数量，停止处理
                }

                processedCount++;

                // 卫星信息
                SatInSystem sat = ds.getSatellite();
                String satId = sat.getSystem().name() + "-" + String.format("%02d", sat.getPRN());

                // 历元时间
                String epochTime = ds.getDate().toString();

                // 每颗卫星包含的观测量
                List<ObsFileInfo.SatObservation> satObservations = new ArrayList<>();
                List<ObservationData> odList = ds.getObservationData();
                List<ObsFileInfo.ObservationValue> values = new ArrayList<>();

                for (ObservationData od : odList) {
                    String typeName = od.getObservationType().getName();
                    obsTypesSet.add(typeName);
                    Double value = Double.isNaN(od.getValue()) ? null : od.getValue();
                    Integer lossOfLock = od.getLossOfLockIndicator();
                    Integer ss = null;
                    values.add(new ObsFileInfo.ObservationValue(typeName, value, lossOfLock, ss));
                }

                satObservations.add(new ObsFileInfo.SatObservation(satId, values));
                epochList.add(new ObsFileInfo.EpochObservation(epochTime, satObservations));
            }

            System.out.println("处理了 " + processedCount + " 个观测数据集（总共 " + dataSets.size() + " 个）");
            System.out.println("观测类型: " + obsTypesSet);

            // 构造 DTO 返回
            ObsFileInfo result = new ObsFileInfo(
                    markerName,
                    observerName,
                    agencyName,
                    receiverNumber,
                    receiverType,
                    receiverVersion,
                    approxPos,
                    new ArrayList<>(obsTypesSet),
                    epochList
            );

            System.out.println("=== 观测文件解析完成，返回 " + processedCount + " 个历元 ===");
            return result;

        } catch (Exception e) {
            System.err.println("=== 观测文件解析失败 ===");
            System.err.println("错误信息: " + e.getMessage());
            e.printStackTrace();
            throw e;
        }
    }

    /**
     * 上传并解析导航文件 (.nav) - 最小工作版本
     */
    @PostMapping("/uploadNav")
    public NavFileInfo uploadNavFile(@RequestParam("file") MultipartFile file) throws Exception {
        File tempFile = File.createTempFile("rinex-", ".nav");
        file.transferTo(tempFile);

        RinexNavigation nav = rinexNavigationService.parseNavFile(tempFile);
        RinexNavigationHeader header = nav.getHeader();

        // 获取基本头信息
        String program = "RINEX " + String.format("%.2f", header.getFormatVersion());
        String runBy = "Unknown";
        String creationDate = header.getCreationDate() != null ? header.getCreationDate().toString() : null;
        String fileType = "NAVIGATION";

        List<NavFileInfo.EphemerisData> ephList = new ArrayList<>();

        // 只返回头信息，确保API正常工作
        System.out.println("导航文件解析成功，但星历数据提取需要调试");

        return new NavFileInfo(program, runBy, creationDate, fileType, ephList);
    }
}

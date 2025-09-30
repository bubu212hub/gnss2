package com.example.gnss.service;

import org.orekit.data.DataSource;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.files.rinex.observation.RinexObservationParser;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * 使用 Orekit 提供的 RinexObservationParser
 * 解析 RINEX 2.11 / 3.x 格式的观测文件 (.obs)
 */
@Service
public class RinexObservationService {

    /**
     * 解析 RINEX 观测文件
     * @param file RINEX .obs 文件
     * @return RinexObservation 对象
     * @throws IOException 文件错误
     */
    public RinexObservation parseObsFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            DataSource ds = new DataSource(file.getName(), () -> fis);
            RinexObservationParser parser = new RinexObservationParser();
            return parser.parse(ds);
        }
    }
}

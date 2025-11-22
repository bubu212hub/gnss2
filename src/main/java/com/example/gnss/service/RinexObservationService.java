package com.example.gnss.service;

import org.orekit.data.DataSource;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.files.rinex.observation.RinexObservationParser;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@Service
public class RinexObservationService {

    public RinexObservation parseObsFile(File file) throws IOException {
        RinexObservationParser parser = new RinexObservationParser();
        // 使用正确的 DataSource 构造函数
        DataSource dataSource = new DataSource(file.getName(),
                () -> Files.newInputStream(file.toPath()));
        return parser.parse(dataSource);
    }
}
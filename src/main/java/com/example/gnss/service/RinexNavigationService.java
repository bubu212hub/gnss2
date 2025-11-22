package com.example.gnss.service;

import org.orekit.data.DataSource;
import org.orekit.files.rinex.navigation.RinexNavigation;
import org.orekit.files.rinex.navigation.RinexNavigationParser;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

@Service
public class RinexNavigationService {

    public RinexNavigation parseNavFile(File file) throws IOException {
        RinexNavigationParser parser = new RinexNavigationParser();
        // 使用正确的 DataSource 构造函数
        DataSource dataSource = new DataSource(file.getName(),
                () -> Files.newInputStream(file.toPath()));
        return parser.parse(dataSource);
    }
}
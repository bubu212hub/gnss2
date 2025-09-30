package com.example.gnss.service;

import org.orekit.data.DataSource;
import org.orekit.files.rinex.navigation.RinexNavigationParser;
import org.orekit.files.rinex.navigation.RinexNavigation;
import org.springframework.stereotype.Service;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;

/**
 * 使用 Orekit 提供的 RinexNavigationParser
 * 解析 RINEX 2.11 / 3.x 格式的导航文件 (.nav)
 */
@Service
public class RinexNavigationService {

    /**
     * 解析 RINEX 导航文件
     * @param file RINEX .nav 文件
     * @return RinexNavigation 对象，包含所有卫星星历
     * @throws IOException 文件错误
     */
    public RinexNavigation parseNavFile(File file) throws IOException {
        try (FileInputStream fis = new FileInputStream(file)) {
            // Orekit 的 DataSource 封装输入流
            DataSource ds = new DataSource(file.getName(), () -> fis);

            // 创建导航文件解析器（支持 RINEX 2.x 和 3.x）
            RinexNavigationParser parser = new RinexNavigationParser();

            // 解析文件，返回 RinexNavigation 对象
            return parser.parse(ds);
        }
    }
}

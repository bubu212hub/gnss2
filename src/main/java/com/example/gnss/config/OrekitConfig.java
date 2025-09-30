package com.example.gnss.config;

import org.orekit.data.DataContext;
import org.orekit.data.DataProvidersManager;
import org.orekit.data.DirectoryCrawler;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.File;

@Configuration
public class OrekitConfig {

    @Value("${orekit.data.path}")  // 注入 application.properties 中的 orekit.data.path 属性
    private String orekitDataPath;

    @Bean
    public DataProvidersManager dataProvidersManager() {
        // Orekit 13.x 用法
        DataProvidersManager manager = DataContext.getDefault().getDataProvidersManager();

        // 使用配置的路径创建 File 对象
        File orekitData = new File(orekitDataPath);
        if (orekitData.exists()) {
            manager.addProvider(new DirectoryCrawler(orekitData));
            System.out.println("📂 已加载 Orekit 数据目录: " + orekitData.getAbsolutePath());
        } else {
            System.err.println("⚠ Orekit 数据目录不存在: " + orekitData.getAbsolutePath());
        }

        return manager;
    }
}
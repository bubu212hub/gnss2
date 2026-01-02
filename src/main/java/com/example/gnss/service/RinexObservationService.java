package com.example.gnss.service;

import org.orekit.data.DataSource;
import org.orekit.files.rinex.observation.RinexObservation;
import org.orekit.files.rinex.observation.RinexObservationParser;
import org.springframework.stereotype.Service;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.stream.Collectors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

@Service
public class RinexObservationService {

    // 匹配所有非 ASCII 字符 (U+0080 到 U+FFFF)
    private static final Pattern NON_ASCII_PATTERN = Pattern.compile("[^\\p{ASCII}]");

    // 匹配所有 ASCII 控制字符 (U+0000 到 U+001F) 和 DEL (U+007F)，但不包括 Tab, LF, CR, ESC
    // 这些控制字符是 RINEX 文件中绝不应该出现的，如果出现在关键位置会破坏解析。
    private static final Pattern CONTROL_CHAR_PATTERN = Pattern.compile("[\\p{Cntrl}&&[^\\t\\n\\r]]");

    public RinexObservation parseObsFile(File file) throws IOException {

        String processedContent;

        // 核心步骤 1：使用 ISO_8859_1 (Latin-1) 读取，确保字节和字符一一对应，保留固定列宽。
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                new FileInputStream(file), StandardCharsets.ISO_8859_1))) {

            processedContent = reader.lines()
                    .map(line -> {
                        String cleanLine = line.replaceAll("\\uFEFF", ""); // 移除 BOM

                        // 步骤 2.1：将所有非 ASCII 字符替换成等量的空格，维持行长。
                        Matcher nonAsciiMatcher = NON_ASCII_PATTERN.matcher(cleanLine);
                        StringBuffer sb = new StringBuffer();
                        while (nonAsciiMatcher.find()) {
                            nonAsciiMatcher.appendReplacement(sb, " ".repeat(nonAsciiMatcher.group().length()));
                        }
                        nonAsciiMatcher.appendTail(sb);
                        String partiallyCleaned = sb.toString();

                        // 步骤 2.2：将所有 ASCII 控制字符替换成单个空格，进一步清理。
                        // 这些字符在 Latin-1 读取后是单字符，直接替换为等长空格。
                        return CONTROL_CHAR_PATTERN.matcher(partiallyCleaned).replaceAll(" ");
                    })
                    // 确保最后一行也有换行符，以防止某些解析器问题
                    .collect(Collectors.joining(System.lineSeparator())) + System.lineSeparator();
        }

        // 核心步骤 3：使用 StringDataSource 进行解析，将清理后的字符串转换回字节流 (UTF-8) 传递给 Orekit。
        DataSource dataSource = new DataSource(file.getName(), () -> new ByteArrayInputStream(
                processedContent.getBytes(StandardCharsets.UTF_8)
        ));

        // 4. 执行解析
        RinexObservationParser parser = new RinexObservationParser();
        try {
            return parser.parse(dataSource);
        } catch (Exception e) {
            // 捕获异常，打印更友好的信息
            System.err.println("Orekit 解析观测文件时遇到致命问题，请检查文件格式是否标准，特别是时间标记和卫星系统标识符。错误信息: " + e.getMessage());
            throw new IOException("解析 RINEX 文件失败: " + e.getMessage(), e);
        }
    }
}
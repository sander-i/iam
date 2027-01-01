// SPDX-License-Identifier: MIT
// Copyright (c) 2026 sander

package io.gitee.sandero.iam.infrastructure.util;

import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;

import java.nio.charset.StandardCharsets;

/**
 * CSV 导出辅助：单元格公式注入中和 + 带 BOM 的附件响应。
 */
public final class CsvUtil {

    private CsvUtil() {
    }

    /** 中和单元格值：跳过前导空白后以 = + - @ 开头的值会被表格软件当作公式执行。 */
    public static String cell(Object v) {
        if (v == null) return "";
        String s = String.valueOf(v);
        int i = 0;
        while (i < s.length() && Character.isWhitespace(s.charAt(i))) {
            i++;
        }
        if (i < s.length()) {
            char first = s.charAt(i);
            if (first == '=' || first == '+' || first == '-' || first == '@') {
                s = "'" + s;
            }
        }
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) {
            return "\"" + s.replace("\"", "\"\"") + "\"";
        }
        return s;
    }

    /** 构造 UTF-8 BOM 的 CSV 附件响应，便于 Excel 直接打开。 */
    public static ResponseEntity<byte[]> file(String filename, String content) {
        byte[] bytes = ("\uFEFF" + content).getBytes(StandardCharsets.UTF_8);
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"" + filename + "\"")
                .contentType(MediaType.parseMediaType("text/csv;charset=UTF-8"))
                .body(bytes);
    }
}

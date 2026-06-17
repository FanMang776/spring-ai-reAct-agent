package com.example.reactagent.tool.file;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 文件搜索工具 — 支持按内容模式或文件名 Glob 搜索。
 * <p>
 * 功能：
 * <ul>
 *   <li>按内容正则搜索（类似 ripgrep）</li>
 *   <li>按文件名 Glob 模式搜索</li>
 *   <li>支持按文件类型过滤</li>
 *   <li>自动跳过二进制文件</li>
 * </ul>
 */
public class SearchFilesTool implements Tool {

    /** 最大搜索结果数，避免返回过多结果 */
    private static final int MAX_RESULTS = 50;

    @Override
    public String name() {
        return "search_files";
    }

    @Override
    public String description() {
        return """
            Search files by content pattern (ripgrep-style) or filename glob.
            Parameters:
            - directory (string, required): Root directory to search in
            - pattern (string, optional): Content regex pattern to search for
            - glob (string, optional): Filename glob pattern (e.g., "**/*.java")
            - fileTypes (string, optional): Comma-separated file extensions (e.g., ".java,.xml")
            - caseSensitive (boolean, optional): Default false (case-insensitive)
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "directory", Map.of("type", "string", "description", "Root directory to search in"),
                "pattern", Map.of("type", "string", "description", "Content regex pattern"),
                "glob", Map.of("type", "string", "description", "Filename glob pattern"),
                "fileTypes", Map.of("type", "string", "description", "Comma-separated file extensions"),
                "caseSensitive", Map.of("type", "boolean", "description", "Case-sensitive search")
            ),
            "required", List.of("directory")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String directory = (String) params.get("directory");
        Path root = Path.of(directory);

        // 校验目录
        if (!Files.isDirectory(root)) {
            return ToolResult.fail("Directory not found: " + directory);
        }

        // 读取参数
        String pattern = (String) params.getOrDefault("pattern", "");
        String glob = (String) params.getOrDefault("glob", "");
        String fileTypes = (String) params.getOrDefault("fileTypes", "");
        boolean caseSensitive = Boolean.TRUE.equals(params.get("caseSensitive"));

        try {
            if (!pattern.isEmpty()) {
                // 按内容模式搜索
                return searchContent(root, pattern, fileTypes, caseSensitive);
            } else if (!glob.isEmpty()) {
                // 按文件名 Glob 搜索
                return searchByGlob(root, glob);
            } else {
                return ToolResult.fail("Either 'pattern' or 'glob' must be specified");
            }
        } catch (Exception e) {
            return ToolResult.fail("Search failed: " + e.getMessage());
        }
    }

    /**
     * 按内容模式搜索文件。
     * 遍历目录下所有文本文件，查找包含指定模式的行。
     */
    private ToolResult searchContent(Path root, String pattern, String fileTypes, boolean caseSensitive) throws IOException {
        Set<String> extensions = parseExtensions(fileTypes);
        List<String> results = new ArrayList<>();

        // 预编译正则 Pattern，提高匹配效率
        Pattern compiledPattern;
        try {
            compiledPattern = caseSensitive
                ? Pattern.compile(pattern)
                : Pattern.compile(pattern, Pattern.CASE_INSENSITIVE);
        } catch (Exception e) {
            return ToolResult.fail("Invalid regex pattern: " + e.getMessage());
        }

        try (var files = Files.walk(root)) {
            files.filter(Files::isRegularFile)
                 .filter(p -> extensions.isEmpty() || extensions.contains(getExtension(p)))
                 .filter(p -> !isBinary(p))
                 .forEach(file -> {
                     try {
                         List<String> lines = Files.readAllLines(file);
                         for (int i = 0; i < lines.size() && results.size() < MAX_RESULTS; i++) {
                             String line = lines.get(i);
                             if (compiledPattern.matcher(line).find()) {
                                 results.add(root.relativize(file) + ":" + (i + 1) + ": " + line.trim());
                             }
                         }
                     } catch (IOException ignored) {}
                 });
        }

        if (results.isEmpty()) {
            return ToolResult.ok("No matches found for pattern: " + pattern);
        }
        return ToolResult.ok(String.format("Found %d match(es):\n%s",
            results.size(), String.join("\n", results)));
    }

    /**
     * 按 Glob 模式搜索文件名。
     * 使用 Java NIO 的 PathMatcher 进行匹配。
     */
    private ToolResult searchByGlob(Path root, String glob) throws IOException {
        PathMatcher matcher = FileSystems.getDefault().getPathMatcher("glob:" + glob);
        List<String> matches = new ArrayList<>();

        try (var files = Files.walk(root)) {
            files.filter(Files::isRegularFile)
                 .filter(p -> matcher.matches(p) || matcher.matches(root.relativize(p)))
                 .limit(MAX_RESULTS)
                 .forEach(p -> matches.add(root.relativize(p).toString()));
        }

        if (matches.isEmpty()) {
            return ToolResult.ok("No files matching glob: " + glob);
        }
        return ToolResult.ok(String.format("Found %d file(s):\n%s",
            matches.size(), String.join("\n", matches)));
    }

    /** 解析文件类型过滤参数为扩展名集合 */
    private Set<String> parseExtensions(String fileTypes) {
        if (fileTypes == null || fileTypes.isBlank()) return Set.of();
        return Arrays.stream(fileTypes.split(","))
            .map(String::trim)
            .map(s -> s.startsWith(".") ? s.toLowerCase() : "." + s.toLowerCase())
            .collect(Collectors.toSet());
    }

    /** 获取文件扩展名（小写） */
    private String getExtension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase();
    }

    /** 判断是否为二进制文件（跳过搜索） */
    private boolean isBinary(Path path) {
        String name = path.getFileName().toString().toLowerCase();
        return name.endsWith(".class") || name.endsWith(".jar")
            || name.endsWith(".png") || name.endsWith(".jpg")
            || name.endsWith(".gif") || name.endsWith(".pdf");
    }

    @Override
    public Safety safety() {
        return Safety.SAFE;
    }
}

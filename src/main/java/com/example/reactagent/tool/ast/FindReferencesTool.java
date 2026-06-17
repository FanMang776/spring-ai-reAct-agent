package com.example.reactagent.tool.ast;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.expr.SimpleName;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Find all references to a symbol across Java source files.
 * <p>
 * Walks through a directory, parses .java files with JavaParser,
 * and finds all SimpleName nodes matching the target symbol name.
 */
public class FindReferencesTool implements Tool {

    private static final int MAX_RESULTS = 50;

    @Override
    public String name() {
        return "find_references";
    }

    @Override
    public String description() {
        return """
            Find all references to a symbol across Java source files.
            Parameters:
            - directory (string, required): Root directory to search in
            - symbol (string, required): Symbol name to find references for
            - fileTypes (string, optional): Comma-separated file extensions (default: .java)
            Returns: list of file:line references with context
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "directory", Map.of("type", "string", "description", "Root directory to search in"),
                "symbol", Map.of("type", "string", "description", "Symbol name to find references for"),
                "fileTypes", Map.of("type", "string", "description", "Comma-separated file extensions (default: .java)")
            ),
            "required", List.of("directory", "symbol")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String directory = (String) params.get("directory");
        String symbol = (String) params.get("symbol");
        String fileTypes = (String) params.getOrDefault("fileTypes", ".java");

        if (directory == null || directory.isBlank()) {
            return ToolResult.fail("Parameter 'directory' is required");
        }
        if (symbol == null || symbol.isBlank()) {
            return ToolResult.fail("Parameter 'symbol' is required");
        }

        Path root = Path.of(directory);
        if (!Files.isDirectory(root)) {
            return ToolResult.fail("Directory not found: " + directory);
        }

        Set<String> extensions = parseExtensions(fileTypes);
        List<String> results = new ArrayList<>();

        try (Stream<Path> fileStream = Files.walk(root)) {
            List<Path> javaFiles = fileStream
                .filter(Files::isRegularFile)
                .filter(p -> extensions.isEmpty() || extensions.contains(getExtension(p)))
                .filter(p -> !isBinary(p))
                .collect(Collectors.toList());

            for (Path file : javaFiles) {
                if (results.size() >= MAX_RESULTS) break;
                try {
                    CompilationUnit cu = StaticJavaParser.parse(file.toFile());
                    List<SimpleName> names = cu.findAll(SimpleName.class);
                    for (SimpleName sn : names) {
                        if (results.size() >= MAX_RESULTS) break;
                        if (sn.getIdentifier().equals(symbol)) {
                            int line = sn.getBegin().map(p -> p.line).orElse(0);
                            String context = getContextLine(file, line);
                            results.add(root.relativize(file) + ":" + line + ": " + context);
                        }
                    }
                } catch (Exception ignored) {
                    // Skip files that fail to parse
                }
            }
        } catch (IOException e) {
            return ToolResult.fail("Failed to walk directory: " + e.getMessage());
        }

        if (results.isEmpty()) {
            return ToolResult.ok("No references found for symbol: " + symbol);
        }

        // Trim to max results
        if (results.size() > MAX_RESULTS) {
            results = results.subList(0, MAX_RESULTS);
        }

        return ToolResult.ok(String.format("Found %d reference(s) for symbol '%s':\n%s",
            results.size(), symbol, String.join("\n", results)));
    }

    private String getContextLine(Path file, int lineNumber) {
        try {
            var lines = Files.readAllLines(file);
            if (lineNumber > 0 && lineNumber <= lines.size()) {
                return lines.get(lineNumber - 1).trim();
            }
        } catch (IOException ignored) {
        }
        return "";
    }

    private Set<String> parseExtensions(String fileTypes) {
        if (fileTypes == null || fileTypes.isBlank()) return Set.of();
        return Arrays.stream(fileTypes.split(","))
            .map(String::trim)
            .map(s -> s.startsWith(".") ? s.toLowerCase() : "." + s.toLowerCase())
            .collect(Collectors.toSet());
    }

    private String getExtension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot).toLowerCase();
    }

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

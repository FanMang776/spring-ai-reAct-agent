package com.example.reactagent.tool.ast;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Quick overview of a file's structure: all types, methods, and fields with line numbers.
 * <p>
 * A more compact version of ParseCodeTool for fast file preview.
 */
public class FileStructureTool implements Tool {

    @Override
    public String name() {
        return "file_structure";
    }

    @Override
    public String description() {
        return """
            Quick overview of a file's structure: all types, methods, and fields with line numbers.
            Parameters:
            - path (string, required): Absolute path to the .java file
            Returns: condensed structure overview
            """;
    }

    @Override
    public Map<String, Object> parameters() {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                "path", Map.of("type", "string", "description", "Absolute path to the .java file")
            ),
            "required", List.of("path")
        );
    }

    @Override
    public ToolResult execute(Map<String, Object> params) {
        String pathStr = (String) params.get("path");
        if (pathStr == null || pathStr.isBlank()) {
            return ToolResult.fail("Parameter 'path' is required");
        }

        Path path = Path.of(pathStr);

        if (!Files.exists(path)) {
            return ToolResult.fail("File not found: " + pathStr);
        }

        if (!pathStr.endsWith(".java")) {
            return ToolResult.fail("Not a Java file: " + pathStr);
        }

        try {
            long totalLines = Files.lines(path).count();
            CompilationUnit cu = StaticJavaParser.parse(new File(pathStr));
            StringBuilder sb = new StringBuilder();

            // File header
            sb.append("File: ").append(pathStr).append(" (").append(totalLines).append(" lines)\n");

            // Imports count
            var imports = cu.getImports();
            sb.append("Imports: ").append(imports.size()).append("\n");

            // Types
            List<TypeDeclaration<?>> types = cu.getTypes();
            sb.append("Types:\n");

            for (TypeDeclaration<?> type : types) {
                appendCompactType(sb, type, 0);
            }

            return ToolResult.ok(sb.toString().strip());

        } catch (com.github.javaparser.ParseProblemException e) {
            return ToolResult.fail("Parse error: " + e.getMessage());
        } catch (IOException e) {
            return ToolResult.fail("Failed to read file: " + e.getMessage());
        } catch (Exception e) {
            return ToolResult.fail("Unexpected error: " + e.getMessage());
        }
    }

    private void appendCompactType(StringBuilder sb, TypeDeclaration<?> type, int indent) {
        String ind = "  ".repeat(indent);

        String kind;
        if (type.isEnumDeclaration()) {
            kind = "enum";
        } else if (type instanceof ClassOrInterfaceDeclaration coi && coi.isInterface()) {
            kind = "interface";
        } else if (type.isAnnotationDeclaration()) {
            kind = "@interface";
        } else {
            kind = "class";
        }

        // Type line with line range
        sb.append(ind).append("  [").append(kind).append("] ").append(type.getNameAsString());
        type.getBegin().ifPresent(begin ->
            type.getEnd().ifPresent(end ->
                sb.append(" (lines ").append(begin.line).append("-").append(end.line).append(")")
            )
        );
        sb.append("\n");

        // Superclass / interfaces (compact)
        if (type.isClassOrInterfaceDeclaration()) {
            var classDecl = type.asClassOrInterfaceDeclaration();
            classDecl.getExtendedTypes().stream()
                .findFirst()
                .ifPresent(superClass ->
                    sb.append(ind).append("    extends ").append(superClass.getNameAsString()).append("\n")
                );
            var impls = classDecl.getImplementedTypes();
            if (!impls.isEmpty()) {
                sb.append(ind).append("    implements ")
                    .append(impls.stream()
                        .map(ClassOrInterfaceType::getNameAsString)
                        .collect(Collectors.joining(", ")))
                    .append("\n");
            }
        }

        // Fields (compact format)
        boolean hasFields = false;
        for (FieldDeclaration field : type.getFields()) {
            for (VariableDeclarator var : field.getVariables()) {
                if (!hasFields) {
                    sb.append(ind).append("    Fields:\n");
                    hasFields = true;
                }
                sb.append(ind).append("      - ").append(var.getNameAsString())
                    .append(": ").append(var.getType().asString());
                field.getBegin().ifPresent(pos ->
                    sb.append("  (line ").append(pos.line).append(")")
                );
                sb.append("\n");
            }
        }

        // Methods (compact format)
        List<MethodDeclaration> methods = type.getMethods();
        if (!methods.isEmpty()) {
            sb.append(ind).append("    Methods:\n");
            for (MethodDeclaration method : methods) {
                sb.append(ind).append("      - ")
                    .append(method.getNameAsString()).append("(");
                sb.append(method.getParameters().stream()
                    .map(p -> p.getType().asString())
                    .collect(Collectors.joining(", ")));
                sb.append("): ").append(method.getType().asString());

                method.getBegin().ifPresent(begin -> {
                    method.getEnd().ifPresent(end -> {
                        sb.append("  (line ").append(begin.line);
                        int bodyLines = end.line - begin.line - 1;
                        if (bodyLines > 0) {
                            sb.append(", ").append(bodyLines).append(" lines");
                        }
                        sb.append(")");
                    });
                });
                sb.append("\n");
            }
        }

        // Nested types
        type.getMembers().stream()
            .filter(m -> m instanceof TypeDeclaration)
            .map(m -> (TypeDeclaration<?>) m)
            .forEach(nested -> {
                sb.append("\n");
                appendCompactType(sb, nested, indent + 1);
            });
    }

    @Override
    public Safety safety() {
        return Safety.SAFE;
    }
}

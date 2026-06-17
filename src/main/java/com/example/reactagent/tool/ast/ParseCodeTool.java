package com.example.reactagent.tool.ast;

import com.example.reactagent.tool.Safety;
import com.example.reactagent.tool.Tool;
import com.example.reactagent.tool.ToolResult;
import com.github.javaparser.StaticJavaParser;
import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.NodeList;
import com.github.javaparser.ast.Modifier;
import com.github.javaparser.ast.body.*;
import com.github.javaparser.ast.type.ClassOrInterfaceType;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Parse a Java source file and return structured code information.
 * <p>
 * Extracts package, imports, and for each type (class/interface/enum/record):
 * - name, kind, modifiers, superclass, interfaces
 * - each method: signature, modifiers, line range, body line count
 * - each field: name, type, modifiers
 */
public class ParseCodeTool implements Tool {

    @Override
    public String name() {
        return "parse_code";
    }

    @Override
    public String description() {
        return """
            Parse a Java source file and return structured code information.
            Parameters:
            - path (string, required): Absolute path to the .java file
            Returns: package, imports, and for each type (class/interface/enum/record):
              - name, kind, modifiers, superclass, interfaces
              - each method: signature, modifiers, line range, body line count
              - each field: name, type, modifiers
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
            CompilationUnit cu = StaticJavaParser.parse(new File(pathStr));
            StringBuilder sb = new StringBuilder();

            // Package
            cu.getPackageDeclaration().ifPresent(pkg ->
                sb.append("Package: ").append(pkg.getNameAsString()).append("\n\n")
            );

            // Imports
            var imports = cu.getImports();
            if (!imports.isEmpty()) {
                sb.append("Imports (").append(imports.size()).append("):\n");
                imports.forEach(imp ->
                    sb.append("  ").append(imp.getNameAsString()).append("\n")
                );
                sb.append("\n");
            }

            // Types
            List<TypeDeclaration<?>> types = cu.getTypes();
            sb.append("Types (").append(types.size()).append("):\n");

            for (TypeDeclaration<?> type : types) {
                sb.append("\n");
                appendTypeInfo(sb, type, 0);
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

    private void appendTypeInfo(StringBuilder sb, TypeDeclaration<?> type, int indent) {
        String ind = "  ".repeat(indent);

        // Kind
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

        // Modifiers
        String modifiers = formatModifiers(type.getModifiers());

        // Basic info
        sb.append(ind).append("[").append(kind).append("] ")
            .append(modifiers).append(" ")
            .append(type.getNameAsString());

        // Begin/end line
        type.getBegin().ifPresent(begin ->
            type.getEnd().ifPresent(end ->
                sb.append(" (lines ").append(begin.line).append("-").append(end.line).append(")")
            )
        );
        sb.append("\n");

        // Superclass
        if (type.isClassOrInterfaceDeclaration()) {
            var classDecl = type.asClassOrInterfaceDeclaration();
            classDecl.getExtendedTypes().stream()
                .findFirst()
                .ifPresent(superClass ->
                    sb.append(ind).append("  extends ").append(superClass.getNameAsString()).append("\n")
                );

            // Interfaces
            var implemented = classDecl.getImplementedTypes();
            if (!implemented.isEmpty()) {
                sb.append(ind).append("  implements ");
                sb.append(implemented.stream()
                    .map(ClassOrInterfaceType::getNameAsString)
                    .collect(Collectors.joining(", ")));
                sb.append("\n");
            }
        }

        // Fields
        List<FieldDeclaration> fields = type.getFields();
        if (!fields.isEmpty()) {
            sb.append(ind).append("  Fields:\n");
            for (FieldDeclaration field : fields) {
                String fieldMods = formatModifiers(field.getModifiers());
                for (VariableDeclarator var : field.getVariables()) {
                    sb.append(ind).append("    - ")
                        .append(fieldMods).append(" ")
                        .append(var.getType().asString()).append(" ")
                        .append(var.getNameAsString());
                    field.getBegin().ifPresent(pos ->
                        sb.append(" (line ").append(pos.line).append(")")
                    );
                    sb.append("\n");
                }
            }
        }

        // Methods
        List<MethodDeclaration> methods = type.getMethods();
        if (!methods.isEmpty()) {
            sb.append(ind).append("  Methods:\n");
            for (MethodDeclaration method : methods) {
                sb.append(ind).append("    - ");

                // Access modifier
                String methodMods = formatModifiers(method.getModifiers());
                if (!methodMods.isEmpty()) {
                    sb.append(methodMods).append(" ");
                }

                // Return type
                sb.append(method.getType().asString()).append(" ");

                // Name + parameters
                sb.append(method.getNameAsString()).append("(");
                sb.append(method.getParameters().stream()
                    .map(p -> p.getType().asString() + " " + p.getNameAsString())
                    .collect(Collectors.joining(", ")));
                sb.append(")");

                // Line range
                method.getBegin().ifPresent(begin -> {
                    method.getEnd().ifPresent(end -> {
                        int bodyLines = end.line - begin.line - 1;
                        sb.append(" (line ").append(begin.line);
                        if (bodyLines > 0) {
                            sb.append(", ").append(bodyLines).append(" body lines");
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
            .forEach(nestedType -> {
                sb.append("\n");
                appendTypeInfo(sb, nestedType, indent + 1);
            });
    }

    private String formatModifiers(NodeList<Modifier> modifiers) {
        return modifiers.stream()
            .map(m -> m.getKeyword().asString())
            .collect(Collectors.joining(" "));
    }

    @Override
    public Safety safety() {
        return Safety.SAFE;
    }
}

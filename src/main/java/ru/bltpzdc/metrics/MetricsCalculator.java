package ru.bltpzdc.metrics;

import lombok.experimental.UtilityClass;
import ru.bltpzdc.ClassInfo;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@UtilityClass
public class MetricsCalculator {
    
    public static int calculateWMC(ClassInfo classInfo) {
        return nonConstructorMethods(classInfo).stream()
            .mapToInt(ClassInfo.MethodInfo::getComplexity)
            .sum();
    }
    
    public static int calculateDIT(ClassInfo classInfo, Map<String, ClassInfo> allClasses) {
        var children = findDirectChildren(classInfo, allClasses);
        if (children.isEmpty()) {
            return 0;
        }
        
        int maxDepth = 0;
        for (var child : children) {
            maxDepth = Math.max(maxDepth, 1 + calculateDIT(child, allClasses));
        }
        return maxDepth;
    }
    
    public static int calculateNOC(ClassInfo classInfo, Map<String, ClassInfo> allClasses) {
        var className = classInfo.getClassName();
        return (int)allClasses.values().stream()
            .filter(c -> c.getSuperClasses().contains(className))
            .count();
    }
    
    public static int calculateCBO(ClassInfo classInfo, Map<String, ClassInfo> allClasses) {
        Set<String> coupled = new HashSet<>();
        var selfName = classInfo.getFullyQualifiedName() != null
            ? classInfo.getFullyQualifiedName()
            : classInfo.getClassName();
        
        for (var usedType : classInfo.getUsedTypes()) {
            addCoupling(usedType, allClasses, coupled);
        }
        
        for (var field : classInfo.getFields()) {
            addCoupling(field.getType(), allClasses, coupled);
        }
        
        coupled.remove(null);
        coupled.remove(selfName);
        return coupled.size();
    }
    
    public static int calculateRFC(ClassInfo classInfo) {
        var methods = nonConstructorMethods(classInfo);
        var m = methods.size();
        Set<String> calledMethods = new HashSet<>();
        
        for (var method : methods) {
            calledMethods.addAll(method.getCalledMethods());
        }
        
        var r = calledMethods.size();
        return m + r;
    }
    
    public static int calculateLCOM(ClassInfo classInfo) {
        var methods = nonConstructorMethods(classInfo);
        
        if (methods.size() <= 1) {
            return 0;
        }
        
        int ucm = 0;
        int cm = 0;
        
        for (int i = 0; i < methods.size(); i++) {
            for (int j = i + 1; j < methods.size(); j++) {
                var method1 = methods.get(i);
                var method2 = methods.get(j);
                
                boolean shareFields = method1.getAccessedFields().stream()
                    .anyMatch(field -> method2.getAccessedFields().contains(field));
                
                if (shareFields) {
                    cm++;
                } else {
                    ucm++;
                }
            }
        }
        
        return Math.max(0, ucm - cm);
    }
    
    private static List<ClassInfo.MethodInfo> nonConstructorMethods(ClassInfo classInfo) {
        return classInfo.getMethods().stream()
            .filter(method -> !method.isConstructor())
            .collect(Collectors.toList());
    }
    
    private static void addCoupling(String rawType,
                                    Map<String, ClassInfo> allClasses,
                                    Set<String> collector) {
        var normalized = normalizeTypeName(rawType);
        if (normalized == null || isPrimitive(normalized)) {
            return;
        }
        
        var resolved = findClassByName(normalized, allClasses);
        if (resolved != null) {
            collector.add(resolved.getFullyQualifiedName());
        } else {
            collector.add(normalized);
        }
    }
    
    private static String normalizeTypeName(String raw) {
        if (raw == null) {
            return null;
        }
        var sanitized = raw
            .replaceAll("<.*?>", "")
            .replace("[]", "")
            .trim();
        return sanitized.isEmpty() ? null : sanitized;
    }
    
    private static boolean isPrimitive(String name) {
        return switch (name) {
            case "byte", "short", "int", "long", "float", "double",
                 "boolean", "char", "void" -> true;
            default -> false;
        };
    }

    private static ClassInfo findClassByName(String name, Map<String, ClassInfo> allClasses) {
        var found = allClasses.get(name);
        if (found != null) {
            return found;
        }

        var simpleName = name.contains(".") ? name.substring(name.lastIndexOf('.') + 1) : name;
        return allClasses.values().stream()
            .filter(c -> c.getClassName().equals(simpleName) || c.getFullyQualifiedName().equals(name))
            .findFirst()
            .orElse(null);
    }
    
    private static List<ClassInfo> findDirectChildren(ClassInfo parent, Map<String, ClassInfo> allClasses) {
        var parentName = parent.getClassName();
        var parentFqn = parent.getFullyQualifiedName();
        return allClasses.values().stream()
            .filter(candidate -> candidate.getSuperClasses().stream()
                .anyMatch(superName ->
                    superName.equals(parentName) ||
                    (parentFqn != null && superName.equals(parentFqn))))
            .collect(Collectors.toList());
    }
}


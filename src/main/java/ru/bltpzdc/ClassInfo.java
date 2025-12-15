package ru.bltpzdc;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Data
@Builder
@AllArgsConstructor
@NoArgsConstructor
public class ClassInfo {
    private String className;
    private String packageName;
    private String fullyQualifiedName;
    
    private final List<String> superClasses = new ArrayList<>();
    private final List<String> implementedInterfaces = new ArrayList<>();
    private final List<MethodInfo> methods = new ArrayList<>();
    private final List<FieldInfo> fields = new ArrayList<>();
    private final Set<String> usedTypes = new HashSet<>();
    
    @Data
    @Builder
    @AllArgsConstructor
    public static class MethodInfo {
        private final String name;
        private final boolean isConstructor;
        private final int complexity;
        private final Set<String> accessedFields = new HashSet<>();
        private final Set<String> calledMethods = new HashSet<>();
    }
    
    @Data
    @Builder
    @AllArgsConstructor
    public static class FieldInfo {
        private final String name;
        private final String type;
    }
}


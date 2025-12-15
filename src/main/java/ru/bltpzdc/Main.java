package ru.bltpzdc;

import com.github.javaparser.StaticJavaParser;
import ru.bltpzdc.metrics.MetricsCalculator;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;

public class Main {
    private static final String FORMAT = "%-30s %6s %6s %6s %6s %6s %6s%n";
    public static void main(String[] args) {
        var resourcesDir = args.length > 0 
            ? args[0] 
            : "src/main/resources";
        
        var resourcesPath = Paths.get(resourcesDir);
        
        if (!Files.exists(resourcesPath) || !Files.isDirectory(resourcesPath)) {
            System.err.println("Resources directory not found: " + resourcesDir);
            return;
        }
        
        System.out.println("Start read directory " + resourcesPath.toAbsolutePath());
        
        Map<String, ClassInfo> allClasses = new HashMap<>();
        
        try (Stream<Path> paths = Files.walk(resourcesPath)) {
            paths.filter(Files::isRegularFile)
                 .filter(path -> path.toString().endsWith(".java"))
                 .forEach(javaFile -> {
                     try {
                         parseJavaFile(javaFile, allClasses);
                     } catch (IOException e) {
                         System.err.println("Error parsing " + javaFile + ": " + e.getMessage());
                     }
                 });
        } catch (IOException e) {
            System.err.println("Error reading resources directory: " + e.getMessage());
            return;
        }
        
        if (allClasses.isEmpty()) {
            System.out.println("No Java classes found in resources directory.");
            return;
        }
        
        System.out.printf(FORMAT, 
            "Class", "WMC", "DIT", "NOC", "CBO", "RFC", "LCOM");
        System.out.println("-".repeat(80));
        
        allClasses.forEach((className, classInfo) -> {
            var wmc = MetricsCalculator.calculateWMC(classInfo);
            var dit = MetricsCalculator.calculateDIT(classInfo, allClasses);
            var noc = MetricsCalculator.calculateNOC(classInfo, allClasses);
            var cbo = MetricsCalculator.calculateCBO(classInfo, allClasses);
            var rfc = MetricsCalculator.calculateRFC(classInfo);
            var lcom = MetricsCalculator.calculateLCOM(classInfo);
            
            System.out.printf(FORMAT,
                className, wmc, dit, noc, cbo, rfc, lcom);
        });
    }
    
    private static void parseJavaFile(Path javaFile, Map<String, ClassInfo> allClasses) throws IOException {
        var unit = StaticJavaParser.parse(javaFile);
        
        var visitor = new ClassInfoVisitor();
        var classInfos = visitor.collect(unit);
        
        for (var classInfo : classInfos) {
            var className = classInfo.getFullyQualifiedName();
            if (className == null || className.isBlank()) {
                className = classInfo.getClassName();
            }
            if (className != null) {
                allClasses.put(className, classInfo);
            }
        }
    }
}

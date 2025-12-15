package ru.bltpzdc;

import com.github.javaparser.ast.CompilationUnit;
import com.github.javaparser.ast.body.CallableDeclaration;
import com.github.javaparser.ast.body.ClassOrInterfaceDeclaration;
import com.github.javaparser.ast.body.ConstructorDeclaration;
import com.github.javaparser.ast.body.FieldDeclaration;
import com.github.javaparser.ast.body.MethodDeclaration;
import com.github.javaparser.ast.body.VariableDeclarator;
import com.github.javaparser.ast.expr.FieldAccessExpr;
import com.github.javaparser.ast.expr.MethodCallExpr;
import com.github.javaparser.ast.expr.NameExpr;
import com.github.javaparser.ast.stmt.DoStmt;
import com.github.javaparser.ast.stmt.ForEachStmt;
import com.github.javaparser.ast.stmt.ForStmt;
import com.github.javaparser.ast.stmt.IfStmt;
import com.github.javaparser.ast.stmt.SwitchEntry;
import com.github.javaparser.ast.stmt.SwitchStmt;
import com.github.javaparser.ast.stmt.WhileStmt;
import com.github.javaparser.ast.visitor.VoidVisitorAdapter;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.List;

public class ClassInfoVisitor extends VoidVisitorAdapter<Void> {

    private final List<ClassInfo> classInfos = new ArrayList<>();
    private final Deque<ClassInfo> classInfoStack = new ArrayDeque<>();
    private String currentPackage;
    private ClassInfo.MethodInfo currentMethod;

    public List<ClassInfo> collect(CompilationUnit unit) {
        classInfos.clear();
        classInfoStack.clear();
        currentMethod = null;
        currentPackage = unit.getPackageDeclaration()
            .map(pkg -> pkg.getNameAsString())
            .orElse(null);
        visit(unit, null);
        return new ArrayList<>(classInfos);
    }

    @Override
    public void visit(ClassOrInterfaceDeclaration classDeclaration, Void arg) {
        if (classDeclaration.isInterface()) {
            return;
        }

        var classInfo = new ClassInfo();
        classInfo.setPackageName(currentPackage);
        classInfo.setClassName(classDeclaration.getNameAsString());
        classInfo.setFullyQualifiedName(buildQualifiedName(classDeclaration));

        classDeclaration.getExtendedTypes().forEach(extendedType ->
            classInfo.getSuperClasses().add(extendedType.getNameAsString())
        );

        classDeclaration.getImplementedTypes().forEach(implType ->
            classInfo.getImplementedInterfaces().add(implType.getNameAsString())
        );

        classInfoStack.push(classInfo);
        super.visit(classDeclaration, arg);
        classInfoStack.pop();

        classInfos.add(classInfo);
    }

    @Override
    public void visit(FieldDeclaration fieldDeclaration, Void arg) {
        var currentClass = currentClassInfo();
        if (currentClass == null) {
            return;
        }

        fieldDeclaration.getVariables().forEach(variable -> {
            var fieldInfo = new ClassInfo.FieldInfo(
                variable.getNameAsString(),
                fieldDeclaration.getElementType().asString()
            );
            currentClass.getFields().add(fieldInfo);
            currentClass.getUsedTypes().add(fieldDeclaration.getElementType().asString());
        });
        super.visit(fieldDeclaration, arg);
    }

    @Override
    public void visit(ConstructorDeclaration ctorDeclaration, Void arg) {
        var currentClass = currentClassInfo();
        if (currentClass == null) {
            return;
        }

        var methodInfo = ClassInfo.MethodInfo.builder()
            .name(ctorDeclaration.getNameAsString())
            .isConstructor(true)
            .complexity(calculateComplexity(ctorDeclaration))
            .build();

        currentMethod = methodInfo;
        super.visit(ctorDeclaration, arg);
        currentClass.getMethods().add(methodInfo);
        currentMethod = null;
    }

    @Override
    public void visit(MethodDeclaration methodDeclaration, Void arg) {
        var currentClass = currentClassInfo();
        if (currentClass == null) {
            return;
        }

        var methodInfo = ClassInfo.MethodInfo.builder()
            .name(methodDeclaration.getNameAsString())
            .isConstructor(false)
            .complexity(calculateComplexity(methodDeclaration))
            .build();

        currentMethod = methodInfo;
        super.visit(methodDeclaration, arg);
        currentClass.getMethods().add(methodInfo);
        currentMethod = null;
    }

    @Override
    public void visit(FieldAccessExpr fieldAccessExpr, Void arg) {
        var currentClass = currentClassInfo();
        if (currentMethod != null && currentClass != null) {
            var fieldName = fieldAccessExpr.getNameAsString();
            if (isFieldOfCurrentClass(fieldName, currentClass)) {
                currentMethod.getAccessedFields().add(fieldName);
            }
        }
        super.visit(fieldAccessExpr, arg);
    }

    @Override
    public void visit(NameExpr nameExpr, Void arg) {
        var currentClass = currentClassInfo();
        if (currentMethod != null && currentClass != null) {
            var name = nameExpr.getNameAsString();
            if (isFieldOfCurrentClass(name, currentClass)) {
                currentMethod.getAccessedFields().add(name);
            }
        }
        super.visit(nameExpr, arg);
    }

    @Override
    public void visit(MethodCallExpr methodCallExpr, Void arg) {
        if (currentMethod != null) {
            currentMethod.getCalledMethods().add(methodCallExpr.getNameAsString());
        }

        var currentClass = currentClassInfo();
        if (currentClass != null) {
            methodCallExpr.getScope().ifPresent(scope -> {
                if (scope.isNameExpr()) {
                    var candidate = scope.asNameExpr().getNameAsString();
                    if (!isFieldOfCurrentClass(candidate, currentClass)) {
                        currentClass.getUsedTypes().add(candidate);
                    }
                }
            });
        }

        super.visit(methodCallExpr, arg);
    }

    @Override
    public void visit(VariableDeclarator variableDeclarator, Void arg) {
        var currentClass = currentClassInfo();
        if (currentClass != null) {
            currentClass.getUsedTypes().add(variableDeclarator.getType().asString());
        }
        super.visit(variableDeclarator, arg);
    }

    public List<ClassInfo> getClassInfos() {
        return new ArrayList<>(classInfos);
    }

    private String buildQualifiedName(ClassOrInterfaceDeclaration declaration) {
        var baseName = declaration.getNameAsString();
        var parent = classInfoStack.peek();
        if (parent != null && parent.getFullyQualifiedName() != null) {
            return parent.getFullyQualifiedName() + "$" + baseName;
        }
        return currentPackage != null ? currentPackage + "." + baseName : baseName;
    }

    private ClassInfo currentClassInfo() {
        return classInfoStack.peek();
    }

    private int calculateComplexity(CallableDeclaration<?> callable) {
        var complexityVisitor = new ComplexityVisitor();
        callable.accept(complexityVisitor, null);
        return complexityVisitor.getComplexity();
    }

    private boolean isFieldOfCurrentClass(String name, ClassInfo classInfo) {
        return classInfo.getFields().stream()
            .anyMatch(field -> field.getName().equals(name));
    }

    private static class ComplexityVisitor extends VoidVisitorAdapter<Void> {
        private int complexity = 1;

        public int getComplexity() {
            return complexity;
        }

        @Override
        public void visit(IfStmt ifStmt, Void arg) {
            complexity++;
            super.visit(ifStmt, arg);
        }

        @Override
        public void visit(WhileStmt whileStmt, Void arg) {
            complexity++;
            super.visit(whileStmt, arg);
        }

        @Override
        public void visit(ForStmt forStmt, Void arg) {
            complexity++;
            super.visit(forStmt, arg);
        }

        @Override
        public void visit(ForEachStmt forEachStmt, Void arg) {
            complexity++;
            super.visit(forEachStmt, arg);
        }

        @Override
        public void visit(SwitchStmt switchStmt, Void arg) {
            complexity++;
            super.visit(switchStmt, arg);
        }

        @Override
        public void visit(SwitchEntry switchEntry, Void arg) {
            if (!switchEntry.getLabels().isEmpty()) {
                complexity++;
            }
            super.visit(switchEntry, arg);
        }

        @Override
        public void visit(DoStmt doStmt, Void arg) {
            complexity++;
            super.visit(doStmt, arg);
        }
    }
}


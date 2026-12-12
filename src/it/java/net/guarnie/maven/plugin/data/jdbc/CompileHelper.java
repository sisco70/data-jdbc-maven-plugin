package net.guarnie.maven.plugin.data.jdbc;

import javax.tools.JavaCompiler;
import javax.tools.JavaFileObject;
import javax.tools.StandardJavaFileManager;
import javax.tools.ToolProvider;
import java.io.File;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

public class CompileHelper {
    private CompileHelper() {}

    /**
     * Compiles all Java files located in the specified directory and its subdirectories.
     *
     * @param sourceDir the root directory containing the Java source files to be compiled
     * @return true if the compilation succeeds and false if there are no Java files to compile
     * @throws Exception if an error occurs during compilation or file reading
     */
    public static boolean compile(Path sourceDir) throws Exception {
        JavaCompiler compiler = ToolProvider.getSystemJavaCompiler();
        if (compiler == null) throw new IllegalStateException("No Java compilers found. Make sure you test with a JDK and not just a JRE");

        List<File> javaFiles;
        try (Stream<Path> walk = Files.walk(sourceDir)) {
            javaFiles = walk
                    .filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().endsWith(".java"))
                    .map(Path::toFile)
                    .toList();
        }
        if (javaFiles.isEmpty()) return false;

        try (StandardJavaFileManager fileManager = compiler.getStandardFileManager(null, null, null)) {
            Iterable<? extends JavaFileObject> compilationUnits = fileManager.getJavaFileObjectsFromFiles(javaFiles);
            JavaCompiler.CompilationTask task = compiler.getTask(null, fileManager, null, null, null, compilationUnits);
            return Boolean.TRUE.equals(task.call());
        }
    }
}



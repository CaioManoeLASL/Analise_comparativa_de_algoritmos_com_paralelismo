import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.stream.*;
import javax.tools.*;

public class Compile {
    public static void main(String[] a) throws Exception {
        JavaCompiler jc = ToolProvider.getSystemJavaCompiler();
        if (jc == null) { System.err.println("Instale um JDK 17+ (não apenas o JRE)."); System.exit(1); }
        Files.createDirectories(Path.of("out"));
        List<String> arqs;
        try (Stream<Path> s = Files.list(Path.of("src"))) {
            arqs = s.map(Path::toString).filter(f -> f.endsWith(".java")).collect(Collectors.toList());
        }
        List<String> args = new ArrayList<>(List.of("-d", "out", "-cp", "lib/jocl-2_0_4.jar", "-encoding", "UTF-8"));
        args.addAll(arqs);
        int rc = jc.run(null, null, null, args.toArray(new String[0]));
        System.exit(rc);
    }
}

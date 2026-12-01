import java.nio.file.*;
import java.util.*;

public class Main {

    public static void main(String[] args) throws Exception {
        if (args.length == 0) { uso(); return; }
        boolean janela = Arrays.asList(args).contains("--janela");
        if (!janela) System.setProperty("java.awt.headless", "true");

        switch (args[0]) {
            case "contar" -> contar(args);
            case "benchmark" -> {
                if (args.length < 2) { uso(); return; }
                Map<String, String> o = opcoes(args, 2);
                int[] esc = Arrays.stream(o.getOrDefault("--escalas", "10,40").split(","))
                        .filter(s -> !s.isBlank()).mapToInt(Integer::parseInt).toArray();
                Benchmark.executar(args[1], Path.of(o.getOrDefault("--textos", "textos")),
                        Integer.parseInt(o.getOrDefault("--amostras", "5")), esc,
                        Path.of(o.getOrDefault("--saida", "resultados")), janela, o.containsKey("--sem-gpu"));
            }
            case "graficos" -> {
                Map<String, String> o = opcoes(args, 1);
                Path saida = Path.of(o.getOrDefault("--saida", "resultados"));
                var resumo = Estatistica.resumir(Csv.lerResultados(saida.resolve("resultados.csv")));
                Csv.salvarResumo(saida.resolve("resumo.csv"), resumo);
                var imgs = Graficos.gerar(resumo, saida.resolve("graficos"));
                System.out.println("Gráficos gerados em " + saida.resolve("graficos").toAbsolutePath());
                if (janela) Graficos.mostrar(imgs);
            }
            default -> uso();
        }
    }

    private static void contar(String[] a) throws Exception {
        if (a.length < 3) { uso(); return; }
        byte[] texto = Files.readAllBytes(Path.of(a[1]));
        byte[] w = TextoUtil.palavra(a[2]);
        int threads = a.length > 3 ? Integer.parseInt(a[3]) : Runtime.getRuntime().availableProcessors();
        int chunk = a.length > 4 ? Integer.parseInt(a[4]) : 256;

        Resultado r = SerialCPU.contar(texto, w);
        System.out.printf(Locale.ROOT, "SerialCPU: %d ocorrências em %.1f ms%n", r.ocorrencias(), r.ms());
        r = ParallelCPU.contar(texto, w, threads);
        System.out.printf(Locale.ROOT, "ParallelCPU (%d threads): %d ocorrências em %.1f ms%n", threads, r.ocorrencias(), r.ms());
        try (ParallelGPU gpu = new ParallelGPU()) {
            r = gpu.contar(texto, w, chunk);
            System.out.printf(Locale.ROOT, "ParallelGPU (%s, chunk=%d): %d ocorrências em %.1f ms (+ %.0f ms de inicialização)%n",
                    gpu.descricao, chunk, r.ocorrencias(), r.ms(), gpu.inicializacaoMs);
        } catch (Throwable e) {
            System.out.println("ParallelGPU: indisponível neste computador (" + e + ")");
        }
        System.out.println("(execução única, sem aquecimento da JVM; use 'benchmark' para medições confiáveis)");
    }

    private static Map<String, String> opcoes(String[] a, int de) {
        Map<String, String> m = new HashMap<>();
        for (int i = de; i < a.length; i++) {
            if (!a[i].startsWith("--")) continue;
            if (i + 1 < a.length && !a[i + 1].startsWith("--")) m.put(a[i], a[++i]);
            else m.put(a[i], "true");
        }
        return m;
    }

    private static void uso() {
        System.out.println("""
            Uso:
              contar    <arquivo.txt> <palavra> [threads] [chunk]
              benchmark <palavra> [--textos dir] [--amostras N] [--escalas 10,40] [--saida dir] [--sem-gpu] [--janela]
              graficos  [--saida dir] [--janela]""");
    }
}

import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class Benchmark {
    private Benchmark() { }

    record Dataset(String nome, byte[] bytes) { }

    static void executar(String palavraTxt, Path textos, int amostras, int[] escalas,
                         Path saida, boolean janela, boolean semGpu) throws Exception {
        byte[] w = TextoUtil.palavra(palavraTxt);
        String palavra = palavraTxt.trim().toLowerCase(Locale.ROOT);
        Files.createDirectories(saida);

        List<Dataset> datasets = carregar(textos, escalas);
        int cores = Runtime.getRuntime().availableProcessors();
        int[] threads = configuracoesThreads(cores);
        int[] chunks = { 32, 128, 512, 2048 };

        System.out.printf("Palavra: \"%s\" | amostras por configuração: %d (+1 aquecimento descartado) | núcleos lógicos: %d%n",
                palavra, amostras, cores);

        ParallelGPU gpu = null;
        if (!semGpu) {
            try {
                gpu = new ParallelGPU();
                System.out.printf("OpenCL: %s | inicialização: %.0f ms (fora das medições)%n", gpu.descricao, gpu.inicializacaoMs);
                if (!gpu.ehGpu) System.out.println("AVISO: nenhuma GPU encontrada; os resultados 'ParallelGPU' vêm de um dispositivo OpenCL de CPU.");
            } catch (Throwable e) {
                System.out.println("ParallelGPU indisponível, será ignorada: " + e);
            }
        }

        List<Registro> regs = new ArrayList<>();
        try {
            for (Dataset d : datasets) {
                System.out.printf("%n== %s (%d bytes) ==%n", d.nome(), d.bytes().length);
                long esperado = SerialCPU.contar(d.bytes(), w).ocorrencias();

                medir(regs, d, palavra, "SerialCPU", "-", amostras, esperado, () -> SerialCPU.contar(d.bytes(), w));
                for (int t : threads)
                    medir(regs, d, palavra, "ParallelCPU", "threads=" + t, amostras, esperado,
                            () -> ParallelCPU.contar(d.bytes(), w, t));
                if (gpu != null) {
                    final ParallelGPU g = gpu;
                    for (int c : chunks) {
                        try {
                            medir(regs, d, palavra, "ParallelGPU", "chunk=" + c, amostras, esperado,
                                    () -> g.contar(d.bytes(), w, c));
                        } catch (Throwable e) {
                            System.out.println("  ParallelGPU chunk=" + c + " falhou: " + e);
                        }
                    }
                }
            }
        } finally {
            if (gpu != null) gpu.close();
        }

        Csv.salvarResultados(saida.resolve("resultados.csv"), regs);
        List<Estatistica.Linha> resumo = Estatistica.resumir(regs);
        Csv.salvarResumo(saida.resolve("resumo.csv"), resumo);
        List<Path> imgs = Graficos.gerar(resumo, saida.resolve("graficos"));
        System.out.println("\nArquivos gerados em " + saida.toAbsolutePath() + ": resultados.csv, resumo.csv, graficos/*.png");
        if (janela) Graficos.mostrar(imgs);
    }

    interface Execucao { Resultado rodar() throws Exception; }

    private static void medir(List<Registro> regs, Dataset d, String palavra, String metodo, String config,
                              int amostras, long esperado, Execucao ex) throws Exception {
        ex.rodar();
        double soma = 0;
        for (int a = 1; a <= amostras; a++) {
            Resultado r = ex.rodar();
            if (r.ocorrencias() != esperado)
                System.out.printf("  !! DIVERGÊNCIA em %s %s: %d (esperado %d)%n", metodo, config, r.ocorrencias(), esperado);
            regs.add(new Registro(d.nome(), d.bytes().length, palavra, metodo, config, a, r.ocorrencias(), r.ms()));
            soma += r.ms();
        }
        System.out.printf("  %-12s %-12s %8d ocorrências | média %.2f ms%n", metodo, config, esperado, soma / amostras);
    }

    private static List<Dataset> carregar(Path dir, int[] escalas) throws IOException {
        List<Path> arqs;
        try (Stream<Path> s = Files.list(dir)) {
            arqs = s.filter(p -> p.toString().toLowerCase().endsWith(".txt")).sorted().collect(Collectors.toList());
        }
        if (arqs.isEmpty()) throw new IOException("Nenhum .txt encontrado em " + dir.toAbsolutePath());
        List<Dataset> out = new ArrayList<>();
        List<byte[]> todos = new ArrayList<>();
        for (Path p : arqs) {
            byte[] b = Files.readAllBytes(p);
            todos.add(b);
            String nome = p.getFileName().toString().replaceAll("-\\d+\\.txt$", "").replaceAll("\\.txt$", "");
            out.add(new Dataset(nome, b));
        }

        for (int k : escalas) {
            int tam = 0;
            for (byte[] b : todos) tam += b.length + 1;
            byte[] big = new byte[tam * k];
            int pos = 0;
            for (int r = 0; r < k; r++)
                for (byte[] b : todos) {
                    System.arraycopy(b, 0, big, pos, b.length);
                    pos += b.length;
                    big[pos++] = '\n';
                }
            out.add(new Dataset("Combinado_x" + k, big));
        }
        out.sort(Comparator.comparingInt(d -> d.bytes().length));
        return out;
    }

    static int[] configuracoesThreads(int cores) {
        TreeSet<Integer> s = new TreeSet<>();
        for (int t = 1; t < cores; t *= 2) s.add(t);
        s.add(cores);
        return s.stream().mapToInt(Integer::intValue).toArray();
    }
}

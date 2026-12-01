import java.awt.GraphicsEnvironment;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.stream.Collectors;
import javax.imageio.ImageIO;
import javax.swing.*;

final class Graficos {
    private Graficos() { }

    static List<Path> gerar(List<Estatistica.Linha> linhas, Path dir) throws IOException {
        Files.createDirectories(dir);
        List<Path> out = new ArrayList<>();

        Map<String, Long> tam = new LinkedHashMap<>();
        linhas.stream().sorted(Comparator.comparingLong(Estatistica.Linha::tamanho))
              .forEach(l -> tam.putIfAbsent(l.dataset(), l.tamanho()));
        List<String> datasets = new ArrayList<>(tam.keySet());
        List<String> catsDs = datasets.stream()
                .map(d -> d + " (" + mb(tam.get(d)) + ")").collect(Collectors.toList());

        String[] metodos = { "SerialCPU", "ParallelCPU", "ParallelGPU" };

        List<Grafico.Serie> s1 = new ArrayList<>();
        List<Grafico.Serie> s3 = new ArrayList<>();
        for (String m : metodos) {
            double[] v = new double[datasets.size()], e = new double[datasets.size()], sp = new double[datasets.size()];
            boolean algum = false;
            for (int i = 0; i < datasets.size(); i++) {
                final String d = datasets.get(i);
                Optional<Estatistica.Linha> melhor = linhas.stream()
                        .filter(l -> l.dataset().equals(d) && l.metodo().equals(m))
                        .min(Comparator.comparingDouble(Estatistica.Linha::media));
                v[i] = melhor.map(Estatistica.Linha::media).orElse(Double.NaN);
                e[i] = melhor.map(Estatistica.Linha::desvio).orElse(0.0);
                sp[i] = melhor.map(Estatistica.Linha::speedup).orElse(Double.NaN);
                algum |= melhor.isPresent();
            }
            if (!algum) continue;
            String nome = m.equals("SerialCPU") ? m : m + " (melhor config.)";
            s1.add(new Grafico.Serie(nome, v, e));
            if (!m.equals("SerialCPU")) s3.add(new Grafico.Serie(nome, sp, null));
        }
        out.add(salvar(dir, "1_comparacao_metodos.png", Grafico.desenhar(true,
                "Tempo médio de execução por conjunto de dados", "Conjunto de dados (tamanho)",
                "Tempo (ms)", catsDs, s1, true)));
        out.add(salvar(dir, "3_speedup.png", Grafico.desenhar(true,
                "Speedup sobre a versão serial (>1 = mais rápido)", "Conjunto de dados (tamanho)",
                "Speedup (serial / paralelo)", catsDs, s3, false)));

        out.add(salvar(dir, "2_cpu_threads.png", porParametro(linhas, datasets, "ParallelCPU",
                "ParallelCPU: tempo × número de threads", "Número de threads")));

        if (linhas.stream().anyMatch(l -> l.metodo().equals("ParallelGPU")))
            out.add(salvar(dir, "4_gpu_chunk.png", porParametro(linhas, datasets, "ParallelGPU",
                    "ParallelGPU: tempo × bytes por work-item", "Bytes por work-item (chunk)")));
        return out;
    }

    private static BufferedImage porParametro(List<Estatistica.Linha> linhas, List<String> datasets,
                                              String metodo, String titulo, String eixoX) {
        TreeSet<Integer> params = new TreeSet<>();
        for (Estatistica.Linha l : linhas)
            if (l.metodo().equals(metodo)) params.add(num(l.config()));
        List<String> cats = params.stream().map(String::valueOf).collect(Collectors.toList());
        List<Grafico.Serie> series = new ArrayList<>();
        for (String d : datasets) {
            double[] v = new double[cats.size()], e = new double[cats.size()];
            Arrays.fill(v, Double.NaN);
            int idx = 0;
            for (int p : params) {
                final int pp = p;
                Optional<Estatistica.Linha> x = linhas.stream().filter(l -> l.dataset().equals(d)
                        && l.metodo().equals(metodo) && num(l.config()) == pp).findFirst();
                if (x.isPresent()) { v[idx] = x.get().media(); e[idx] = x.get().desvio(); }
                idx++;
            }
            series.add(new Grafico.Serie(d, v, e));
        }
        return Grafico.desenhar(false, titulo, eixoX, "Tempo (ms)", cats, series, true);
    }

    private static int num(String config) {
        return Integer.parseInt(config.substring(config.indexOf('=') + 1));
    }

    private static String mb(long bytes) {
        return String.format(Locale.ROOT, "%.1f MB", bytes / 1_048_576.0);
    }

    private static Path salvar(Path dir, String nome, BufferedImage img) throws IOException {
        Path p = dir.resolve(nome);
        ImageIO.write(img, "png", p.toFile());
        return p;
    }

    static void mostrar(List<Path> imagens) {
        if (GraphicsEnvironment.isHeadless()) {
            System.out.println("Ambiente sem interface gráfica: veja os PNGs na pasta de gráficos.");
            return;
        }
        SwingUtilities.invokeLater(() -> {
            JFrame f = new JFrame("Análise de desempenho – contagem de palavras");
            JTabbedPane abas = new JTabbedPane();
            for (Path p : imagens)
                abas.addTab(p.getFileName().toString().replace(".png", ""), new JScrollPane(new JLabel(new ImageIcon(p.toString()))));
            f.add(abas);
            f.setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
            f.pack();
            f.setLocationRelativeTo(null);
            f.setVisible(true);
        });
    }
}

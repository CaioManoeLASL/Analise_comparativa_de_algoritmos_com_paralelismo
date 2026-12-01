import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

final class Csv {
    private Csv() { }

    static final String CAB_RESULTADOS = "dataset,tamanho_bytes,palavra,metodo,configuracao,amostra,ocorrencias,tempo_ms";
    static final String CAB_RESUMO = "dataset,tamanho_bytes,metodo,configuracao,amostras,media_ms,desvio_ms,min_ms,speedup_vs_serial";

    static void salvarResultados(Path arq, List<Registro> regs) throws IOException {
        List<String> l = new ArrayList<>();
        l.add(CAB_RESULTADOS);
        for (Registro r : regs)
            l.add(String.format(Locale.ROOT, "%s,%d,%s,%s,%s,%d,%d,%.4f",
                    r.dataset(), r.tamanhoBytes(), r.palavra(), r.metodo(), r.config(),
                    r.amostra(), r.ocorrencias(), r.ms()));
        Files.write(arq, l, StandardCharsets.UTF_8);
    }

    static List<Registro> lerResultados(Path arq) throws IOException {
        List<String> linhas = Files.readAllLines(arq, StandardCharsets.UTF_8);
        List<Registro> out = new ArrayList<>();
        for (int i = 1; i < linhas.size(); i++) {
            if (linhas.get(i).isBlank()) continue;
            String[] c = linhas.get(i).split(",");
            out.add(new Registro(c[0], Long.parseLong(c[1]), c[2], c[3], c[4],
                    Integer.parseInt(c[5]), Long.parseLong(c[6]), Double.parseDouble(c[7])));
        }
        return out;
    }

    static void salvarResumo(Path arq, List<Estatistica.Linha> linhas) throws IOException {
        List<String> l = new ArrayList<>();
        l.add(CAB_RESUMO);
        for (Estatistica.Linha x : linhas)
            l.add(String.format(Locale.ROOT, "%s,%d,%s,%s,%d,%.4f,%.4f,%.4f,%.3f",
                    x.dataset(), x.tamanho(), x.metodo(), x.config(), x.n(),
                    x.media(), x.desvio(), x.min(), x.speedup()));
        Files.write(arq, l, StandardCharsets.UTF_8);
    }
}

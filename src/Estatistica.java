import java.util.*;

final class Estatistica {
    private Estatistica() { }

    record Linha(String dataset, long tamanho, String metodo, String config,
                 int n, double media, double desvio, double min, double speedup) { }

    static List<Linha> resumir(List<Registro> regs) {
        Map<String, List<Registro>> grupos = new LinkedHashMap<>();
        for (Registro r : regs)
            grupos.computeIfAbsent(r.dataset() + "|" + r.metodo() + "|" + r.config(), k -> new ArrayList<>()).add(r);

        Map<String, Double> serial = new HashMap<>();
        List<Linha> tmp = new ArrayList<>();
        for (List<Registro> g : grupos.values()) {
            double[] v = g.stream().mapToDouble(Registro::ms).toArray();
            double m = Arrays.stream(v).average().orElse(0);
            double s = 0;
            if (v.length > 1) {
                for (double x : v) s += (x - m) * (x - m);
                s = Math.sqrt(s / (v.length - 1));
            }
            double mn = Arrays.stream(v).min().orElse(0);
            Registro r0 = g.get(0);
            tmp.add(new Linha(r0.dataset(), r0.tamanhoBytes(), r0.metodo(), r0.config(), v.length, m, s, mn, 0));
            if (r0.metodo().equals("SerialCPU")) serial.put(r0.dataset(), m);
        }
        List<Linha> out = new ArrayList<>();
        for (Linha l : tmp) {
            Double base = serial.get(l.dataset());
            double sp = (base == null || l.media() == 0) ? Double.NaN : base / l.media();
            out.add(new Linha(l.dataset(), l.tamanho(), l.metodo(), l.config(), l.n(),
                    l.media(), l.desvio(), l.min(), sp));
        }
        return out;
    }
}

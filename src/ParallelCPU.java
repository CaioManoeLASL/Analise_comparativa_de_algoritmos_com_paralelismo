import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.*;

final class ParallelCPU {
    private ParallelCPU() { }

    static Resultado contar(byte[] texto, byte[] w, int threads) throws Exception {
        long t0 = System.nanoTime();
        int n = texto.length;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        try {
            List<Future<Long>> partes = new ArrayList<>();
            int bloco = (n + threads - 1) / threads;
            for (int ini = 0; ini < n; ini += bloco) {
                final int a = ini, b = Math.min(n, ini + bloco);
                partes.add(pool.submit(() -> contarBloco(texto, a, b, w)));
            }
            long total = 0;
            for (Future<Long> f : partes) total += f.get();
            return new Resultado(total, (System.nanoTime() - t0) / 1e6);
        } finally {
            pool.shutdown();
        }
    }

    private static long contarBloco(byte[] t, int ini, int fim, byte[] w) {
        long c = 0;
        for (int i = ini; i < fim; i++) {
            if (TextoUtil.inicioDePalavra(t, i) && TextoUtil.palavraIgual(t, i, w)) c++;
        }
        return c;
    }
}

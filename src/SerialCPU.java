final class SerialCPU {
    private SerialCPU() { }

    static Resultado contar(byte[] texto, byte[] w) {
        long t0 = System.nanoTime();
        long total = 0;
        int n = texto.length, i = 0;
        while (i < n) {
            if (!TextoUtil.letra(texto[i])) { i++; continue; }
            int j = i;
            while (j < n && TextoUtil.letra(texto[j])) j++;
            if (j - i == w.length) {
                boolean igual = true;
                for (int k = 0; k < w.length; k++) {
                    if (TextoUtil.minuscula(texto[i + k]) != w[k]) { igual = false; break; }
                }
                if (igual) total++;
            }
            i = j;
        }
        return new Resultado(total, (System.nanoTime() - t0) / 1e6);
    }
}

import java.util.Locale;

final class TextoUtil {
    private TextoUtil() { }

    static boolean letra(byte b) {
        return (b >= 'a' && b <= 'z') || (b >= 'A' && b <= 'Z');
    }

    static byte minuscula(byte b) {
        return (b >= 'A' && b <= 'Z') ? (byte) (b + 32) : b;
    }

    static byte[] palavra(String s) {
        String p = s.trim().toLowerCase(Locale.ROOT);
        if (p.isEmpty()) throw new IllegalArgumentException("A palavra não pode ser vazia.");
        byte[] w = new byte[p.length()];
        for (int i = 0; i < w.length; i++) {
            char c = p.charAt(i);
            if (c < 'a' || c > 'z')
                throw new IllegalArgumentException("Use apenas letras de a a z (sem acentos): '" + s + "'");
            w[i] = (byte) c;
        }
        return w;
    }

    static boolean inicioDePalavra(byte[] t, int i) {
        return letra(t[i]) && (i == 0 || !letra(t[i - 1]));
    }

    static boolean palavraIgual(byte[] t, int i, byte[] w) {
        int n = t.length;
        if (i + w.length > n) return false;
        for (int k = 0; k < w.length; k++)
            if (minuscula(t[i + k]) != w[k]) return false;
        return i + w.length == n || !letra(t[i + w.length]);
    }
}

import java.awt.*;
import java.awt.geom.Line2D;
import java.awt.image.BufferedImage;
import java.util.List;
import java.util.Locale;

final class Grafico {
    private Grafico() { }

    record Serie(String nome, double[] v, double[] erro) { }

    private static final Color[] CORES = {
        new Color(0x2E6FBA), new Color(0xE07B28), new Color(0x3AA17E),
        new Color(0xA64DAB), new Color(0xC9423F), new Color(0x7A7A7A)
    };

    static BufferedImage desenhar(boolean barras, String titulo, String eixoX, String eixoY,
                                  List<String> cats, List<Serie> series, boolean log) {
        int W = 1000, H = 620, ml = 95, mr = 30, mt = 65, mb = 125;
        BufferedImage img = new BufferedImage(W, H, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setColor(Color.WHITE);
        g.fillRect(0, 0, W, H);
        int pw = W - ml - mr, ph = H - mt - mb;

        double max = 0, minPos = Double.MAX_VALUE;
        for (Serie s : series)
            for (int i = 0; i < s.v().length; i++) {
                double v = s.v()[i];
                if (Double.isNaN(v)) continue;
                max = Math.max(max, v + (s.erro() == null ? 0 : s.erro()[i]));
                if (v > 0) minPos = Math.min(minPos, v);
            }
        if (max <= 0) max = 1;
        if (minPos == Double.MAX_VALUE) minPos = max / 10;

        double lo, hi, passo = 0;
        if (log) {
            lo = Math.pow(10, Math.floor(Math.log10(minPos / 1.5)));
            hi = Math.pow(10, Math.ceil(Math.log10(max * 1.2)));
            if (hi <= lo) hi = lo * 10;
        } else {
            lo = 0;
            passo = bonito(max * 1.1 / 5);
            hi = Math.ceil(max * 1.1 / passo) * passo;
        }
        final double flo = lo, fhi = hi;
        final boolean flog = log;
        java.util.function.DoubleUnaryOperator py = v -> {
            double f = flog ? (Math.log10(Math.max(v, flo)) - Math.log10(flo)) / (Math.log10(fhi) - Math.log10(flo))
                            : (v - flo) / (fhi - flo);
            return mt + ph * (1 - f);
        };

        g.setColor(Color.BLACK);
        g.setFont(new Font(Font.SANS_SERIF, Font.BOLD, 20));
        centralizar(g, titulo, W / 2, 32);
        g.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));

        if (log) {
            for (double t = lo; t <= hi * 1.0001; t *= 10) linhaY(g, py.applyAsDouble(t), t, ml, pw);
        } else {
            for (double t = 0; t <= hi * 1.0001; t += passo) linhaY(g, py.applyAsDouble(t), t, ml, pw);
        }
        g.setColor(Color.BLACK);
        g.draw(new Line2D.Double(ml, mt, ml, mt + ph));
        g.draw(new Line2D.Double(ml, mt + ph, ml + pw, mt + ph));
        Graphics2D gr = (Graphics2D) g.create();
        gr.rotate(-Math.PI / 2);
        centralizar(gr, eixoY + (log ? " (escala log)" : ""), -(mt + ph / 2), 24);
        gr.dispose();
        centralizar(g, eixoX, ml + pw / 2, mt + ph + 55);

        int nc = Math.max(1, cats.size());
        double gw = (double) pw / nc;
        for (int c = 0; c < cats.size(); c++) {
            g.setColor(Color.BLACK);
            centralizar(g, cats.get(c), (int) (ml + gw * (c + 0.5)), mt + ph + 20);
        }
        for (int s = 0; s < series.size(); s++) {
            Serie sr = series.get(s);
            Color cor = CORES[s % CORES.length];
            double ant = Double.NaN, antY = 0, antX = 0;
            for (int c = 0; c < cats.size() && c < sr.v().length; c++) {
                double v = sr.v()[c];
                if (Double.isNaN(v)) { ant = Double.NaN; continue; }
                double e = sr.erro() == null ? 0 : sr.erro()[c];
                double x;
                g.setColor(cor);
                if (barras) {
                    double bw = gw * 0.8 / series.size();
                    x = ml + gw * c + gw * 0.1 + bw * s + bw / 2;
                    double y = py.applyAsDouble(v), base = py.applyAsDouble(lo);
                    g.fill(new java.awt.geom.Rectangle2D.Double(x - bw / 2, y, bw, Math.max(1, base - y)));
                } else {
                    x = ml + gw * (c + 0.5);
                    double y = py.applyAsDouble(v);
                    if (!Double.isNaN(ant)) {
                        g.setStroke(new BasicStroke(2.2f));
                        g.draw(new Line2D.Double(antX, antY, x, y));
                        g.setStroke(new BasicStroke(1f));
                    }
                    g.fill(new java.awt.geom.Ellipse2D.Double(x - 4, y - 4, 8, 8));
                    ant = v; antX = x; antY = y;
                }
                if (e > 0) {
                    g.setColor(new Color(40, 40, 40));
                    double y1 = py.applyAsDouble(Math.max(v - e, lo * 1.0001)), y2 = py.applyAsDouble(v + e);
                    g.draw(new Line2D.Double(x, y1, x, y2));
                    g.draw(new Line2D.Double(x - 4, y1, x + 4, y1));
                    g.draw(new Line2D.Double(x - 4, y2, x + 4, y2));
                }
            }
        }
        
        int lx = ml, ly = H - 28;
        for (int s = 0; s < series.size(); s++) {
            g.setColor(CORES[s % CORES.length]);
            g.fillRect(lx, ly - 11, 14, 14);
            g.setColor(Color.BLACK);
            String nome = series.get(s).nome();
            g.drawString(nome, lx + 20, ly);
            lx += 40 + g.getFontMetrics().stringWidth(nome);
        }
        g.dispose();
        return img;
    }

    private static void linhaY(Graphics2D g, double y, double valor, int ml, int pw) {
        g.setColor(new Color(225, 225, 225));
        g.draw(new Line2D.Double(ml, y, ml + pw, y));
        g.setColor(Color.BLACK);
        String r = rotulo(valor);
        g.drawString(r, ml - 8 - g.getFontMetrics().stringWidth(r), (float) y + 5);
    }

    private static String rotulo(double v) {
        if (v >= 1 && Math.abs(v - Math.rint(v)) < 1e-9) return String.valueOf((long) Math.rint(v));
        if (v >= 1) return String.format(Locale.ROOT, "%.1f", v);
        return String.format(Locale.ROOT, "%.3f", v);
    }

    private static void centralizar(Graphics2D g, String s, int cx, int y) {
        g.drawString(s, cx - g.getFontMetrics().stringWidth(s) / 2, y);
    }

    private static double bonito(double x) {
        double e = Math.pow(10, Math.floor(Math.log10(x)));
        double f = x / e;
        return (f <= 1 ? 1 : f <= 2 ? 2 : f <= 5 ? 5 : 10) * e;
    }
}

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;
import javax.swing.JFrame;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

final class SaturationChart extends JPanel {
    private static final Color[] COLORS = {
        new Color(191, 45, 59), new Color(20, 89, 190), new Color(26, 122, 67),
        new Color(123, 56, 176), new Color(174, 118, 0), new Color(0, 128, 143),
        new Color(194, 65, 142), new Color(48, 59, 73), new Color(142, 76, 32),
        new Color(68, 103, 140)
    };
    private static final Color INK = new Color(42, 53, 66);
    private final double[][] history;

    SaturationChart(double[][] history) {
        this.history = history;
        setBackground(Color.WHITE);
        setPreferredSize(new Dimension(960, 560));
        setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 13));
    }

    static void open(double[][] history) {
        SwingUtilities.invokeLater(() -> {
            JFrame frame = new JFrame("Tavukların 90 Saniyelik Doygunluk Grafiği");
            frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
            frame.setContentPane(new SaturationChart(history));
            frame.pack();
            frame.setMinimumSize(new Dimension(650, 440));
            frame.setLocationRelativeTo(null);
            frame.setVisible(true);
        });
    }

    @Override
    protected void paintComponent(Graphics graphics) {
        super.paintComponent(graphics);
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int duration = history[0].length - 1;
            int left = 76;
            int top = 64;
            int right = getWidth() - 136;
            int bottom = getHeight() - 61;
            g.setColor(INK);
            g.setFont(getFont().deriveFont(Font.BOLD, 18f));
            g.drawString("Tavukların zaman içindeki doygunluğu", left, 29);
            g.setFont(getFont());
            g.drawString("Doygunluk (%)", left, 50);

            for (int percent = -100; percent <= 100; percent += 25) {
                int y = yAt(percent, top, bottom);
                g.setColor(percent == 0 ? new Color(144, 153, 163) : new Color(225, 231, 236));
                g.drawLine(left, y, right, y);
                g.setColor(INK);
                String label = percent > 0 ? "+" + percent : Integer.toString(percent);
                g.drawString(label, left - 9 - g.getFontMetrics().stringWidth(label), y + 5);
            }
            for (int second = 0; second <= duration; second += 10) {
                int x = left + (right - left) * second / duration;
                g.setColor(new Color(225, 231, 236));
                g.drawLine(x, top, x, bottom);
                g.setColor(INK);
                String label = Integer.toString(second);
                g.drawString(label, x - g.getFontMetrics().stringWidth(label) / 2, bottom + 19);
            }
            g.drawLine(left, top, left, bottom);
            g.drawLine(left, bottom, right, bottom);
            g.drawString("Zaman (sn)", (left + right) / 2 - 32, bottom + 41);

            // Her tavuğun saniyelik kayıtları aynı renkle birleştirilir.
            g.setStroke(new BasicStroke(1.8f));
            for (int id = 0; id < history.length; id++) {
                g.setColor(COLORS[id]);
                Path2D trace = new Path2D.Double();
                trace.moveTo(left, yAt(history[id][0], top, bottom));
                for (int second = 1; second <= duration; second++) {
                    double x = left + (right - left) * second / (double) duration;
                    trace.lineTo(x, yAt(history[id][second], top, bottom));
                }
                g.draw(trace);
                int y = top + 12 + id * 23;
                g.drawLine(right + 18, y - 4, right + 41, y - 4);
                g.setColor(INK);
                g.drawString("Tavuk " + id, right + 49, y);
            }
        } finally {
            g.dispose();
        }
    }

    private static int yAt(double value, int top, int bottom) {
        return top + (int) Math.round((100 - value) * (bottom - top) / 200.0);
    }
}

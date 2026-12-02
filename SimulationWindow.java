import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.lang.reflect.InvocationTargetException;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JProgressBar;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

final class SimulationWindow {
    private JLabel summary;
    private final ChickenPanel[] panels;

    private SimulationWindow(int chickenCount) {
        panels = new ChickenPanel[chickenCount];
    }

    static SimulationWindow open(int chickenCount) throws InterruptedException {
        SimulationWindow window = new SimulationWindow(chickenCount);
        try {
            SwingUtilities.invokeAndWait(window::show);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Simülasyon penceresi açılamadı.", e.getCause());
        }
        return window;
    }

    // Canlı izleme penceresinde her tavuk için bir panel oluşturulur.
    private void show() {
        summary = new JLabel();
        JPanel content = new JPanel(new BorderLayout(0, 10));
        content.setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
        JPanel grid = new JPanel(new GridLayout(0, 2, 8, 8));
        for (int id = 0; id < panels.length; id++) {
            panels[id] = new ChickenPanel(id);
            grid.add(panels[id]);
        }
        summary.setFont(summary.getFont().deriveFont(Font.BOLD, 15f));
        content.add(summary, BorderLayout.NORTH);
        content.add(grid, BorderLayout.CENTER);

        JFrame frame = new JFrame("Kesintili EDF Yemlik Monitörü");
        frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        frame.setContentPane(content);
        frame.pack();
        frame.setSize(Math.max(760, frame.getWidth()), frame.getHeight());
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    void publish(int second, List<Chicken> chickens) {
        // Sonraki saniyede değişebilen tavuk nesnelerini arayüz iş parçacığına verme.
        List<Reading> readings = chickens.stream()
                .map(chicken -> Reading.capture(chicken, second))
                .toList();
        SwingUtilities.invokeLater(() -> render(second, readings));
    }

    private void render(int second, List<Reading> readings) {
        long eating = readings.stream().filter(reading -> reading.state() == Chicken.State.EATING).count();
        long dead = readings.stream().filter(reading -> reading.state() == Chicken.State.DEAD).count();
        summary.setText(String.format("%d / %d sn   |   Yemlik: %d / 3   |   Hayatta: %d   |   Ölü: %d%s",
                second, SimulationMain.DURATION, eating, panels.length - dead, dead,
                second == SimulationMain.DURATION ? "   |   Tamamlandı" : ""));
        for (Reading reading : readings) {
            panels[reading.id()].render(reading);
        }
    }

    private record Reading(int id, Chicken.State state, int meal, int c,
                           int fullness, int t, int hunger, int s) {
        static Reading capture(Chicken chicken, int second) {
            int hunger = switch (chicken.state) {
                case FULL -> chicken.s;
                case HUNGRY -> Math.max(0, chicken.deadline - second);
                case EATING -> chicken.hungerRemainingAtSeat;
                case DEAD -> 0;
            };
            int meal = chicken.state == Chicken.State.EATING ? chicken.mealProgress() : 0;
            return new Reading(chicken.id, chicken.state, meal, chicken.c,
                    chicken.fullnessSeconds(), chicken.t, hunger, chicken.s);
        }
    }

    private static final class ChickenPanel extends JPanel {
        private final JLabel status = new JLabel("", SwingConstants.RIGHT);
        private final JProgressBar meal = new JProgressBar();
        private final JProgressBar fullness = new JProgressBar();
        private final JProgressBar hunger = new JProgressBar();

        ChickenPanel(int id) {
            super(new GridLayout(4, 2, 8, 3));
            setBorder(BorderFactory.createCompoundBorder(
                    BorderFactory.createLineBorder(new Color(200, 209, 216)),
                    BorderFactory.createEmptyBorder(7, 9, 7, 9)));
            JLabel name = new JLabel("Tavuk " + id);
            name.setFont(name.getFont().deriveFont(Font.BOLD));
            status.setFont(status.getFont().deriveFont(Font.BOLD));
            add(name);
            add(status);
            addBar("Yeme ilerlemesi (C)", meal, new Color(83, 160, 96));
            addBar("Kalan tokluk (T)", fullness, new Color(89, 151, 220));
            addBar("Açlık süresi (S)", hunger, new Color(215, 105, 108));
        }

        private void addBar(String name, JProgressBar bar, Color color) {
            bar.setStringPainted(true);
            bar.setForeground(color);
            bar.getAccessibleContext().setAccessibleName(name);
            add(new JLabel(name));
            add(bar);
        }

        void render(Reading reading) {
            switch (reading.state()) {
                case FULL -> setStatus("TOK", new Color(226, 238, 250));
                case HUNGRY -> setStatus("ACIKTI", new Color(255, 235, 183));
                case EATING -> setStatus("YİYOR", new Color(213, 241, 216));
                case DEAD -> setStatus("ÖLÜ", new Color(248, 209, 212));
            }
            updateBar(meal, reading.meal(), reading.c());
            updateBar(fullness, reading.fullness(), reading.t());
            updateBar(hunger, reading.hunger(), reading.s());
        }

        private void setStatus(String text, Color color) {
            status.setText(text);
            setBackground(color);
        }

        private static void updateBar(JProgressBar bar, int value, int max) {
            bar.setMaximum(max);
            bar.setValue(value);
            bar.setString(value + " / " + max + " sn");
        }
    }
}

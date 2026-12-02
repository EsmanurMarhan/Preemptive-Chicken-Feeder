import java.awt.GraphicsEnvironment;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.concurrent.TimeUnit;

public class SimulationMain {
    static final int DURATION = 90;

    // Sırasıyla C (tam doyma), T (tokluk) ve S (açlık dayanma süresi).
    private static final int[][] PARAMETERS = {
        {15, 20, 25}, {4, 15, 6}, {12, 25, 22}, {5, 12, 7}, {15, 30, 28},
        {6, 18, 8}, {10, 22, 15}, {3, 10, 4}, {14, 28, 24}, {7, 19, 10}
    };

    public static void main(String[] args) throws InterruptedException {
        List<String> options = Arrays.asList(args);
        if (options.stream().anyMatch(arg -> !arg.equals("--zor") && !arg.equals("--hizli")
                && !arg.equals("--gui"))) {
            System.out.println("Kullanım: java SimulationMain [--gui] [--zor] [--hizli]");
            return;
        }
        boolean shorterDeadlines = options.contains("--zor");
        boolean fast = options.contains("--hizli");
        boolean showWindow = options.contains("--gui");
        if (showWindow && GraphicsEnvironment.isHeadless()) {
            System.err.println("Swing penceresi için grafik masaüstü gerekiyor.");
            return;
        }
        FeederMonitor feeder = new FeederMonitor();
        List<Chicken> chickens = new ArrayList<>();
        for (int id = 0; id < PARAMETERS.length; id++) {
            int[] values = PARAMETERS[id];
            int s = values[2];
            if (shorterDeadlines) {
                if (id == 0) s = 10;
                if (id == 2) s = 11;
                if (id == 8) s = 12;
            }
            chickens.add(new Chicken(id, values[0], values[1], s, feeder));
        }

        SimulationWindow window = showWindow ? SimulationWindow.open(chickens.size()) : null;
        // Her tavuk için başlangıç anı ve 90 saniyelik doygunluk kaydedilir.
        double[][] history = new double[chickens.size()][DURATION + 1];
        capture(history, chickens, 0);
        if (window != null) {
            window.publish(0, chickens);
        }

        System.out.println("Tavuk çiftliği KESİNTİLİ (PREEMPTIVE) EDF simülasyonu başlıyor...");
        chickens.forEach(Thread::start);
        long start = System.nanoTime();
        try {
            for (int second = 1; second <= DURATION; second++) {
                if (!fast) {
                    long target = start + TimeUnit.SECONDS.toNanos(second);
                    long remaining = target - System.nanoTime();
                    if (remaining > 0) {
                        TimeUnit.NANOSECONDS.sleep(remaining);
                    }
                }
                feeder.tick(chickens);
                capture(history, chickens, second);
                if (window != null) {
                    window.publish(second, chickens);
                }
            }
            feeder.printSummary(chickens);
            if (window != null) {
                SaturationChart.open(history);
            }
        } finally {
            feeder.stop();
            for (Chicken chicken : chickens) {
                chicken.join();
            }
        }
    }

    // Tokluk ve yeme pozitif, açlık negatif, ölüm ise -%100 olarak çizilir.
    private static void capture(double[][] history, List<Chicken> chickens, int second) {
        for (Chicken chicken : chickens) {
            history[chicken.id][second] = switch (chicken.state) {
                case FULL, EATING -> 100.0 * chicken.fullness / (chicken.c * chicken.t);
                case HUNGRY -> -100.0 * (chicken.s - (chicken.deadline - second)) / chicken.s;
                case DEAD -> -100.0;
            };
        }
    }
}

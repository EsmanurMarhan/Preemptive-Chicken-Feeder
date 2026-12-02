// Her tavuk kendi iş parçacığında çalışır. Yemliğe erişimi monitör yönetir.
final class Chicken extends Thread {
    enum State { FULL, HUNGRY, EATING, DEAD }

    final int id;
    final int c;
    final int t;
    final int s;
    private final FeederMonitor feeder;

    State state = State.FULL;
    // Bir saniyelik tokluk c birimdir. Her yeme saniyesi t birim kazandırır.
    int fullness;
    int deadline;
    int eatingPriority;
    int hungerRemainingAtSeat;
    boolean opportunistic;

    Chicken(int id, int c, int t, int s, FeederMonitor feeder) {
        super("Tavuk " + id);
        this.id = id;
        this.c = c;
        this.t = t;
        this.s = s;
        this.feeder = feeder;
        fullness = c * t;
    }

    int fullnessSeconds() {
        return fullness / c;
    }

    int mealProgress() {
        return fullness / t;
    }

    @Override
    public void run() {
        feeder.runChicken(this);
    }
}

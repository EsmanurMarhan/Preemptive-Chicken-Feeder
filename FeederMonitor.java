import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class FeederMonitor {
    private static final int CAPACITY = 3;
    private final List<Chicken> eating = new ArrayList<>();
    private final long startEpoch = System.currentTimeMillis() / 1000;

    private int second;
    private int completed;
    private boolean stopped;

    // Tüm tavuklar aynı saniyeyi tamamladıktan sonra EDF kararı verilir.
    synchronized void runChicken(Chicken chicken) {
        int lastSecond = 0;
        try {
            while (true) {
                while (!stopped && second == lastSecond) {
                    wait();
                }
                if (stopped) {
                    return;
                }
                advance(chicken);
                lastSecond = second;
                completed++;
                notifyAll();
            }
        } catch (InterruptedException e) {
            stop();
            Thread.currentThread().interrupt();
        }
    }

    synchronized void tick(List<Chicken> chickens) throws InterruptedException {
        if (stopped) {
            return;
        }
        completed = 0;
        second++;
        notifyAll();
        while (!stopped && completed < chickens.size()) {
            wait();
        }
        if (!stopped && second < SimulationMain.DURATION) {
            schedule(chickens);
        }
    }

    synchronized void stop() {
        stopped = true;
        notifyAll();
    }

    private void advance(Chicken chicken) {
        switch (chicken.state) {
            case FULL:
                chicken.fullness = Math.max(0, chicken.fullness - chicken.c);
                if (chicken.fullness == 0) {
                    chicken.state = Chicken.State.HUNGRY;
                    chicken.deadline = second + chicken.s;
                }
                break;
            case HUNGRY:
                // Açlık sayacı yalnızca yemlik dışında beklerken işler.
                if (second >= chicken.deadline) {
                    chicken.state = Chicken.State.DEAD;
                    print("", chicken, "ÖLDÜ! Açlık süresi doldu.");
                }
                break;
            case EATING:
                chicken.fullness = Math.min(chicken.c * chicken.t,
                        chicken.fullness + chicken.t);
                if (chicken.fullness == chicken.c * chicken.t) {
                    eating.remove(chicken);
                    chicken.state = Chicken.State.FULL;
                    print("", chicken, String.format("TAM DOYDU. (%d sn tokluk).", chicken.t));
                }
                break;
            case DEAD:
                break;
        }
    }

    private void schedule(List<Chicken> chickens) {
        List<Chicken> hungry = new ArrayList<>();
        List<Chicken> full = new ArrayList<>();
        for (Chicken chicken : chickens) {
            if (chicken.state == Chicken.State.HUNGRY) {
                hungry.add(chicken);
            } else if (chicken.state == Chicken.State.FULL
                    && chicken.fullness < chicken.c * chicken.t) {
                full.add(chicken);
            }
        }
        // EDF: Mutlak ölüm zamanı en yakın olan aç tavuk önce değerlendirilir.
        hungry.sort(Comparator.comparingInt((Chicken c) -> c.deadline)
                .thenComparingInt(c -> c.id));
        for (Chicken chicken : hungry) {
            if (eating.size() == CAPACITY) {
                Chicken leastUrgent = eating.stream()
                        .max(Comparator.comparingInt((Chicken c) -> c.eatingPriority)
                                .thenComparingInt(c -> c.id))
                        .orElseThrow();
                if (chicken.deadline >= leastUrgent.eatingPriority) {
                    break;
                }
                // Yemlik doluysa yalnızca daha acil bir tavuk yer açtırabilir.
                evict(leastUrgent);
            }
            seat(chicken, false);
        }

        // Boş yer kalırsa tok tavukları tahmini ölüm zamanına göre sırala.
        full.sort(Comparator.comparingInt(this::projectedDeadline).thenComparingInt(c -> c.id));
        for (Chicken chicken : full) {
            if (eating.size() == CAPACITY) {
                break;
            }
            seat(chicken, true);
        }
    }

    private int projectedDeadline(Chicken chicken) {
        int secondsUntilHungry = (chicken.fullness + chicken.c - 1) / chicken.c;
        return second + secondsUntilHungry + chicken.s;
    }

    private void seat(Chicken chicken, boolean opportunistic) {
        chicken.opportunistic = opportunistic;
        chicken.eatingPriority = opportunistic ? projectedDeadline(chicken) : chicken.deadline;
        chicken.hungerRemainingAtSeat = opportunistic ? chicken.s : chicken.deadline - second;
        chicken.state = Chicken.State.EATING;
        eating.add(chicken);
        print("++ ", chicken, String.format(
                "%s Oturdu (Tokluk: %d/%d). Yeme sürecine %d/%d sn'den devam edecek.",
                opportunistic ? "Fırsatçı" : "Aç", chicken.fullnessSeconds(), chicken.t,
                chicken.mealProgress(), chicken.c));
    }

    private void evict(Chicken chicken) {
        eating.remove(chicken);
        // Yeme sırasında kazanılan tokluk, yemlikten kalkınca korunur.
        chicken.state = chicken.fullness > 0 ? Chicken.State.FULL : Chicken.State.HUNGRY;
        print("<< ", chicken, String.format("(%s) KOVULDU! Sahip olduğu tokluk: %d/%d sn.",
                chicken.opportunistic ? "Fırsatçı" : "Aç", chicken.fullnessSeconds(), chicken.t));
    }

    synchronized void printSummary(List<Chicken> chickens) {
        long dead = chickens.stream().filter(c -> c.state == Chicken.State.DEAD).count();
        System.out.printf("%n90 saniye tamamlandı. Hayatta: %d | Ölü: %d%n",
                chickens.size() - dead, dead);
        for (Chicken chicken : chickens) {
            System.out.printf("Tavuk %d: %s%n", chicken.id, chicken.state);
        }
    }

    private void print(String prefix, Chicken chicken, String message) {
        System.out.printf("%s[Zaman: %d] Tavuk %d %s%n",
                prefix, startEpoch + second, chicken.id, message);
    }
}

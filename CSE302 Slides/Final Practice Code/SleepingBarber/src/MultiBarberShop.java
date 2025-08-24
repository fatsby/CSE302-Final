import java.util.*;
import java.util.concurrent.ThreadLocalRandom;
import java.util.concurrent.locks.*;

public class MultiBarberShop {
    // ----- shared state -----
    private final int n;                          // number of barbers == number of chairs
    private final ReentrantLock lock = new ReentrantLock(true); // fair lock keeps things tidy

    // Per-chair state (chair i belongs to barber i)
    private final boolean[] chairOccupied;        // someone sitting in chair i?
    private final boolean[] haircutDone;          // completion flag for current customer at i
    private final Condition[] customerArrived;    // barber i waits here for customer
    private final Condition[] finished;           // customer i waits here until haircut done

    // To admit/deny new customers instantly when all chairs are busy
    private int busyChairs = 0;

    public MultiBarberShop(int n) {
        this.n = n;
        chairOccupied = new boolean[n];
        haircutDone   = new boolean[n];
        customerArrived = new Condition[n];
        finished        = new Condition[n];
        for (int i = 0; i < n; i++) {
            customerArrived[i] = lock.newCondition();
            finished[i]        = lock.newCondition();
        }
    }

    /* ===================== Customers ===================== */
    // Returns true if served, false if left due to no free chair
    public boolean customerArrives(int chairId, String name) throws InterruptedException {
        lock.lock();
        try {
            // if the chosen chair is busy, this shop has no waiting room: customer leaves
            if (chairOccupied[chairId]) return false;

            // sit down, wake the barber at this chair
            chairOccupied[chairId] = true;
            haircutDone[chairId] = false;
            busyChairs++;
            System.out.printf("%s sits at chair %d and wakes Barber-%d%n", name, chairId, chairId);
            customerArrived[chairId].signal(); // wake that barber if sleeping

            // wait until this haircut completes
            while (!haircutDone[chairId]) finished[chairId].await();

            // leave the chair (barber will have marked completion and freed the chair)
            System.out.printf("%s leaves chair %d, happy haircut.%n", name, chairId);
            return true;
        } finally {
            lock.unlock();
        }
    }

    /* ===================== Barbers ===================== */
    // Barber thread function for a fixed chair i
    public void barberWork(int i) {
        while (true) {
            // sleep until a customer sits (or continue if one is already there)
            lock.lock();
            try {
                while (!chairOccupied[i]) {
                    System.out.printf("Barber-%d sleeps.%n", i);
                    customerArrived[i].await();
                    // woken by a customer
                }
                System.out.printf("Barber-%d starts cutting at chair %d%n", i, i);
            } catch (InterruptedException e) {
                lock.unlock();
                Thread.currentThread().interrupt();
                return;
            }
            lock.unlock();

            // --- do the haircut outside the lock to allow other chairs to proceed ---
            doHaircut(i);

            // mark completion and free chair
            lock.lock();
            try {
                haircutDone[i] = true;
                chairOccupied[i] = false;
                busyChairs--;
                finished[i].signal();  // wake the customer at chair i
                System.out.printf("Barber-%d finished at chair %d%n", i, i);
            } finally {
                lock.unlock();
            }
        }
    }

    private void doHaircut(int i) {
        try {
            Thread.sleep(ThreadLocalRandom.current().nextInt(200, 600)); // simulate work
        } catch (InterruptedException ignored) {}
    }

    /* ===================== Test harness (main) ===================== */
    public static void main(String[] args) throws InterruptedException {
        final int N = 3; // try 1, 2, 3, ...
        MultiBarberShop shop = new MultiBarberShop(N);

        // Start N barber threads, each tied to chair i
        for (int i = 0; i < N; i++) {
            final int id = i;
            new Thread(() -> shop.barberWork(id), "Barber-" + id).start();
        }

        // Generate customers aimed at random chairs
        Thread customers = new Thread(() -> {
            int c = 0;
            while (c < 30) {
                int chosenChair = ThreadLocalRandom.current().nextInt(N);
                String name = "Customer-" + c++;
                new Thread(() -> {
                    try {
                        boolean served = shop.customerArrives(chosenChair, name);
                        if (!served) {
                            System.out.printf("%s finds chair %d busy and leaves (no waiting).%n",
                                    name, chosenChair);
                        }
                    } catch (InterruptedException ignored) {}
                }).start();

                try { Thread.sleep(ThreadLocalRandom.current().nextInt(60, 140)); }
                catch (InterruptedException ignored) {}
            }
        });
        customers.start();
        customers.join();
        // Let barbers finish remaining haircuts; in a real test you’d stop them via interruption.
        Thread.sleep(2000);
        System.out.println("Demo complete.");
    }
}

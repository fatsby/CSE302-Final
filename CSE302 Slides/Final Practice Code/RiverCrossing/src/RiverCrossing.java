import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Semaphore;
import java.util.concurrent.ThreadLocalRandom;

public class RiverCrossing {
    // counts protected by mutex
    private int hackersWaiting = 0;
    private int employeesWaiting = 0;

    // queues to block chosen participants until a safe boat is formed
    private final Semaphore hackerQueue = new Semaphore(0);
    private final Semaphore employeeQueue = new Semaphore(0);

    // mutex around shared counters & grouping logic
    private final Semaphore mutex = new Semaphore(1);

    // reusable barrier for exactly 4 riders per boat
    private final CyclicBarrier barrier = new CyclicBarrier(4);

    /* ---------------- core API required by the exam ---------------- */

    public void hackerArrives() throws Exception {
        boolean captain = false;

        mutex.acquire();
        hackersWaiting++;
        if (hackersWaiting >= 4) {
            // 4 hackers
            hackerQueue.release(4);
            hackersWaiting -= 4;
            captain = true;
        } else if (hackersWaiting >= 2 && employeesWaiting >= 2) {
            // 2 hackers + 2 employees
            hackerQueue.release(2);
            employeeQueue.release(2);
            hackersWaiting -= 2;
            employeesWaiting -= 2;
            captain = true;
        } else {
            // not enough to form a safe boat yet
            mutex.release();
        }

        hackerQueue.acquire();       // wait until selected for a boat
        board("Hacker");             // get in
        barrier.await();             // wait until the boat is full

        if (captain) {
            rowBoat();
            mutex.release();         // unlock grouping for the next boat
        }
    }

    public void employeeArrives() throws Exception {
        boolean captain = false;

        mutex.acquire();
        employeesWaiting++;
        if (employeesWaiting >= 4) {
            // 4 employees
            employeeQueue.release(4);
            employeesWaiting -= 4;
            captain = true;
        } else if (hackersWaiting >= 2 && employeesWaiting >= 2) {
            // 2 hackers + 2 employees
            hackerQueue.release(2);
            employeeQueue.release(2);
            hackersWaiting -= 2;
            employeesWaiting -= 2;
            captain = true;
        } else {
            // not enough to form a safe boat yet
            mutex.release();
        }

        employeeQueue.acquire();     // wait until selected for a boat
        board("Employee");           // get in
        barrier.await();             // wait until the boat is full

        if (captain) {
            rowBoat();
            mutex.release();         // unlock grouping for the next boat
        }
    }

    /* ---------------- helpers (simulate the actions) ---------------- */

    private void board(String who) {
        System.out.printf("%s boards%n", who);
    }

    private void rowBoat() {
        System.out.println("==> Captain rows the boat across\n");
    }

    /* ---------------- tiny test harness (part 2) ---------------- */

    public static void main(String[] args) throws InterruptedException {
        RiverCrossing rc = new RiverCrossing();

        int N = 24; // total arrivals to test with
        Thread[] people = new Thread[N];

        for (int i = 0; i < N; i++) {
            final boolean isHacker = ThreadLocalRandom.current().nextBoolean();
            people[i] = new Thread(() -> {
                try {
                    if (isHacker) rc.hackerArrives(); else rc.employeeArrives();
                } catch (Exception e) {
                    e.printStackTrace();
                }
            }, (isHacker ? "H" : "E") + i);
            people[i].start();
        }

        for (Thread t : people) t.join();
        System.out.println("All crossings complete.");
    }
}

import java.util.Random;
import java.util.concurrent.Semaphore;
import java.util.concurrent.atomic.AtomicBoolean;

public class Q4AgentConsumers {

    /* ========== Shared table and synchronization ========== */
    static final class Table {
        // One-slot “table”: agent must wait until it’s empty again.
        final Semaphore tableEmpty = new Semaphore(1, true);

        // Agent “notifies” the right consumer by releasing its semaphore.
        final Semaphore needA = new Semaphore(0, true);
        final Semaphore needB = new Semaphore(0, true);
        final Semaphore needC = new Semaphore(0, true);
    }

    enum Ingredient { A, B, C }

    /* ========== (a) Methods called by consumers ========== */
    static abstract class Consumer implements Runnable {
        final Table table;
        final AtomicBoolean running;
        final String name;

        Consumer(Table table, AtomicBoolean running, String name) {
            this.table = table;
            this.running = running;
            this.name = name;
        }

        // block waiting for the agent’s notification for my ingredient
        abstract void waitForMyIngredient() throws InterruptedException;

        @Override
        public void run() {
            try {
                while (running.get()) {
                    waitForMyIngredient();              // wait to be notified
                    // take from table (logical action — single-slot table)
                    System.out.println(name + " picked up & is consuming...");
                    Thread.sleep(150);                  // “consume for a while”
                    table.tableEmpty.release();         // tell agent “table is free”
                }
            } catch (InterruptedException ignored) {}
            System.out.println(name + " done.");
        }
    }

    static final class ConsumerA extends Consumer {
        ConsumerA(Table t, AtomicBoolean r) { super(t, r, "C1 (needs A)"); }
        @Override void waitForMyIngredient() throws InterruptedException { table.needA.acquire(); }
    }
    static final class ConsumerB extends Consumer {
        ConsumerB(Table t, AtomicBoolean r) { super(t, r, "C2 (needs B)"); }
        @Override void waitForMyIngredient() throws InterruptedException { table.needB.acquire(); }
    }
    static final class ConsumerC extends Consumer {
        ConsumerC(Table t, AtomicBoolean r) { super(t, r, "C3 (needs C)"); }
        @Override void waitForMyIngredient() throws InterruptedException { table.needC.acquire(); }
    }

    /* ========== (b) Methods called by the agent ========== */
    static final class Agent implements Runnable {
        final Table table;
        final AtomicBoolean running;
        final Random rnd = new Random();

        Agent(Table table, AtomicBoolean running) {
            this.table = table; this.running = running;
        }

        private void notifyConsumer(Ingredient ing) {
            switch (ing) {
                case A -> table.needA.release();
                case B -> table.needB.release();
                case C -> table.needC.release();
            }
        }

        @Override
        public void run() {
            try {
                while (running.get()) {
                    table.tableEmpty.acquire();              // wait until table is empty
                    Ingredient next = Ingredient.values()[rnd.nextInt(3)];
                    System.out.println("Agent produced: " + next);
                    notifyConsumer(next);                   // notify the right consumer
                    // now wait until that consumer takes it (releases tableEmpty)
                    // (the next loop iteration will acquire() again)
                }
            } catch (InterruptedException ignored) {}
            System.out.println("Agent done.");
        }
    }

    /* ========== (c) main method to test your program ========== */
    public static void main(String[] args) throws InterruptedException {
        Table table = new Table();
        AtomicBoolean running = new AtomicBoolean(true);

        Thread agent = new Thread(new Agent(table, running), "Agent");
        Thread c1 = new Thread(new ConsumerA(table, running), "C1");
        Thread c2 = new Thread(new ConsumerB(table, running), "C2");
        Thread c3 = new Thread(new ConsumerC(table, running), "C3");

        agent.start(); c1.start(); c2.start(); c3.start();

        // Let the simulation run for a short while, then stop.
        Thread.sleep(3000);
        running.set(false);
        // Unblock everyone in case they’re waiting
        table.needA.release(); table.needB.release(); table.needC.release();
        table.tableEmpty.release();

        agent.join(); c1.join(); c2.join(); c3.join();
        System.out.println("Simulation finished.");
    }
}

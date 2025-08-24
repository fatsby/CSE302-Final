import java.util.Arrays;

public class SudokuValidator {

    // The puzzle from the exam figure (classic valid grid)
    private static final int[][] GRID = {
            {6,2,4,5,3,9,1,8,7},
            {5,1,9,7,2,8,6,3,4},
            {8,3,7,6,1,4,2,9,5},
            {1,4,3,8,6,5,7,2,9},
            {9,5,8,2,4,7,3,6,1},
            {7,6,2,3,9,1,4,5,8},
            {3,7,1,9,5,6,8,4,2},
            {4,9,6,1,8,2,5,7,3},
            {2,8,5,4,7,3,9,1,6}
    };

    // Shared results
    private static volatile boolean rowsOK = false;
    private static volatile boolean colsOK = false;
    private static final boolean[] boxOK = new boolean[9];

    public static void main(String[] args) throws InterruptedException {
        Thread rowThread = new Thread(new RowChecker(GRID));
        Thread colThread = new Thread(new ColChecker(GRID));

        // 9 threads for the nine 3×3 boxes
        Thread[] boxThreads = new Thread[9];
        int idx = 0;
        for (int r = 0; r < 9; r += 3) {
            for (int c = 0; c < 9; c += 3) {
                boxThreads[idx] = new Thread(new BoxChecker(GRID, r, c, idx));
                idx++;
            }
        }

        // Start all threads
        rowThread.start();
        colThread.start();
        for (Thread t : boxThreads) t.start();

        // Wait for completion
        rowThread.join();
        colThread.join();
        for (Thread t : boxThreads) t.join();

        // Aggregate result
        boolean allBoxesOK = true;
        for (boolean ok : boxOK) allBoxesOK &= ok;

        boolean valid = rowsOK && colsOK && allBoxesOK;

        // Report
        System.out.println("Rows valid?      " + rowsOK);
        System.out.println("Columns valid?   " + colsOK);
        System.out.println("3x3 boxes valid? " + Arrays.toString(boxOK));
        System.out.println("\nOverall Sudoku solution is " + (valid ? "VALID ✅" : "INVALID ❌"));
    }

    // ---- Helpers ----

    // Checks that an array of 9 ints contains exactly the digits 1..9 once each
    private static boolean isSet1to9(int[] vals) {
        if (vals.length != 9) return false;
        boolean[] seen = new boolean[10]; // index 1..9 used
        for (int v : vals) {
            if (v < 1 || v > 9 || seen[v]) return false;
            seen[v] = true;
        }
        return true;
    }

    // ---- Runnable tasks ----

    // One thread checks all rows
    static class RowChecker implements Runnable {
        private final int[][] grid;
        RowChecker(int[][] g) { this.grid = g; }
        public void run() {
            for (int r = 0; r < 9; r++) {
                int[] row = new int[9];
                for (int c = 0; c < 9; c++) row[c] = grid[r][c];
                if (!isSet1to9(row)) { rowsOK = false; return; }
            }
            rowsOK = true;
        }
    }

    // One thread checks all columns
    static class ColChecker implements Runnable {
        private final int[][] grid;
        ColChecker(int[][] g) { this.grid = g; }
        public void run() {
            for (int c = 0; c < 9; c++) {
                int[] col = new int[9];
                for (int r = 0; r < 9; r++) col[r] = grid[r][c];
                if (!isSet1to9(col)) { colsOK = false; return; }
            }
            colsOK = true;
        }
    }

    // One thread per 3×3 subgrid
    static class BoxChecker implements Runnable {
        private final int[][] grid;
        private final int startR, startC, boxIndex;
        BoxChecker(int[][] g, int sr, int sc, int idx) {
            this.grid = g; this.startR = sr; this.startC = sc; this.boxIndex = idx;
        }
        public void run() {
            int[] vals = new int[9];
            int k = 0;
            for (int r = startR; r < startR + 3; r++)
                for (int c = startC; c < startC + 3; c++)
                    vals[k++] = grid[r][c];
            boxOK[boxIndex] = isSet1to9(vals);
        }
    }
}

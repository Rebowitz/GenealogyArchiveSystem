package gateb.selfcheck;

/**
 * TEST-ONLY D4-43 CP-04: an inert child process for the bounded-execution controls of
 * {@link gateb.guard.OwnerDigestChannel#runBounded}. Modes: {@code print <text>} (prints and exits 0),
 * {@code late <text> <seconds>} (prints a plausible response, then hangs), {@code flood <bytes>} (prints that many bytes),
 * {@code exit <code>}. Touches nothing.
 */
public final class ChildFixture {

    private ChildFixture() {
    }

    public static void main(String[] args) throws Exception {
        switch (args[0]) {
            case "print" -> System.out.print(args[1].replace("\\t", "\t") + "\n");
            case "late" -> {
                System.out.print(args[1].replace("\\t", "\t") + "\n");
                System.out.flush();
                Thread.sleep(Long.parseLong(args[2]) * 1000);
            }
            case "flood" -> {
                byte[] b = new byte[Integer.parseInt(args[1])];
                java.util.Arrays.fill(b, (byte) 'x');
                System.out.write(b);
                System.out.flush();
            }
            case "exit" -> System.exit(Integer.parseInt(args[1]));
            default -> System.exit(64);
        }
    }
}

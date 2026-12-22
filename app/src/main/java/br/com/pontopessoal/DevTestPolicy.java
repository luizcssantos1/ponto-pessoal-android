package br.com.pontopessoal;

/** Pure identifiers/guards for the isolated QA notification path. */
final class DevTestPolicy {
    static final int ALARM_REQUEST = 9100;
    static final long DELAY_MS = 30_000L;
    static final String ACTION = "br.com.pontopessoal.DEV_NOTIFICATION_TEST";

    private DevTestPolicy() {}

    static boolean validSlot(int slot) { return slot == 0 || slot == 2 || slot == 3; }

    static int slotForIndex(int index) {
        switch (index) {
            case 0: return 0;
            case 1: return 2;
            case 2: return 3;
            default: throw new IllegalArgumentException("Invalid reminder selection");
        }
    }

    static int notificationId(int slot) {
        if (!validSlot(slot)) throw new IllegalArgumentException("Invalid reminder slot");
        return 9200 + slot;
    }

    static boolean accepts(boolean enabled, String currentToken, String receivedToken, int slot) {
        return enabled && validSlot(slot) && currentToken != null && !currentToken.isEmpty()
                && currentToken.equals(receivedToken);
    }
}

package br.com.pontopessoal;

/** Regras puras para o horário e texto da notificação de saída. */
final class ReminderPolicy {
    private ReminderPolicy() {}

    /**
     * Calcula o minuto do dia (0..1439) para disparar o lembrete de saída.
     * Quando Entrada, Saída para almoço e Retorno já foram registrados e há meta (> 0),
     * usa a saída prevista ({@link Hours#expectedExit}). Se a saída prevista ultrapassar
     * meia-noite (>= 1440), retorna {@link Hours#EMPTY} para não disparar fora do dia nem
     * voltar ao horário fixo desatualizado. Antes do retorno, usa o horário padrão configurado.
     */
    static int exitMinute(int[] punches, int target, int scheduledExit) {
        int expected = Hours.expectedExit(punches, target);
        if (expected >= 0) return expected < 1440 ? expected : Hours.EMPTY;
        return scheduledExit >= 0 && scheduledExit < 1440 ? scheduledExit : Hours.EMPTY;
    }

    /** Verifica se o dia atual ainda deve receber notificação de saída. */
    static boolean shouldNotifyExit(int[] punches, int target, boolean workday) {
        if (!workday || !Hours.valid(punches) || punches[3] >= 0) return false;
        int expected = Hours.expectedExit(punches, target);
        return expected < 1440;
    }

    static final long AUTO_STOP_MS = 60_000L;

    /** Apenas Entrada (0), Retorno do almoço (2) e Saída prevista (3) tocam como alarme sonoro. */
    static boolean shouldRingAlarm(int slot, boolean alarmEnabled) {
        return alarmEnabled && (slot == 0 || slot == 2 || slot == 3);
    }

    /** Mensagem da notificação de saída (informa a saída prevista quando disponível). */
    static String exitMessage(int[] punches, int target) {
        int expected = Hours.expectedExit(punches, target);
        if (expected >= 0 && expected < 1440) {
            return "Saída prevista (" + Hours.clock(expected) + ") • Registre no sistema da empresa.";
        }
        return Hours.LABELS[3] + " • Registre no sistema da empresa.";
    }
}

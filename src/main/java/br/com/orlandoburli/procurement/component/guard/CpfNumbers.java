package br.com.orlandoburli.procurement.component.guard;

/** The check digits and the mask of a CPF, the Brazilian individual taxpayer number. */
public final class CpfNumbers {

    private CpfNumbers() {
    }

    /** True for eleven digits whose two verification digits are right. */
    public static boolean valid(String digits) {
        if (digits.length() != 11 || digits.chars().distinct().count() == 1) {
            return false;
        }
        return checkDigit(digits, 9) == digits.charAt(9) - '0' && checkDigit(digits, 10) == digits.charAt(10) - '0';
    }

    /** Only the middle digits, as Brazilian transparency portals show it. */
    public static String mask(String digits) {
        return "***." + digits.substring(3, 6) + "." + digits.substring(6, 9) + "-**";
    }

    private static int checkDigit(String digits, int length) {
        int sum = 0;
        for (int i = 0; i < length; i++) {
            sum += (digits.charAt(i) - '0') * (length + 1 - i);
        }
        return sum * 10 % 11 % 10;
    }
}

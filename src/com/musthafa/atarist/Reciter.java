package com.musthafa.atarist;

/** Letter-to-phoneme rules. Faithful port of the add-on's reciter.py. */
final class Reciter {

    private static final byte[] RULES = ReciterTables.ALL_RULES;
    private static final int RULES_LEN = RULES.length;

    private Reciter() {
    }

    private static int rulesAt(int i) {
        return RULES[i] & 0xFF;
    }

    private static int rulesForLetter(int idx) {
        if (idx < 0 || idx >= 27) {
            idx = 0;
        }
        int off = ReciterTables.LETTER_OFFSETS[idx];
        int signed = off >= 0x8000 ? off - 0x10000 : off;
        int pos = RULES_LEN + signed;
        if (pos < 0 || pos >= RULES_LEN) {
            return -1;
        }
        return pos;
    }

    private static int charType(int ch) {
        ch &= 0x7F;
        if (ch >= 96) {
            return 0;
        }
        return ReciterTables.TYPETAB[ch] & 0xFF;
    }

    private static String ucaseCopy(String text) {
        StringBuilder sb = new StringBuilder(text.length() + 1);
        sb.append(' ');
        for (int i = 0; i < text.length(); i++) {
            int ch = text.charAt(i) & 0x7F;
            if (ch >= 0x60) {
                ch &= 0x5F;
            }
            if ((ReciterTables.TYPETAB[ch] & 0xFF) != 0) {
                sb.append((char) ch);
            }
        }
        return sb.toString();
    }

    /** returns {matched?1:0, newPos}. */
    private static int[] checkPrefixRule(int code, String text, int pos) {
        int ch = pos < 0 ? 0 : text.charAt(pos) & 0x7F;

        switch (code) {
            case 1:
                return new int[] {(charType(ch) & ReciterTables.TYPE_LETTER) == 0 ? 1 : 0, pos};
            case 2:
                return new int[] {(charType(ch) & ReciterTables.TYPE_VOWEL) != 0 ? 1 : 0, pos};
            case 3:
                return new int[] {(charType(ch) & ReciterTables.TYPE_VOICED) != 0 ? 1 : 0, pos};
            case 4:
                return new int[] {(charType(ch) & ReciterTables.TYPE_NASAL) != 0 ? 1 : 0, pos};
            case 5: {
                if ((charType(ch) & ReciterTables.TYPE_SIBILANT) != 0) {
                    return new int[] {1, pos};
                }
                if (ch == 'H' && pos > 0) {
                    int prev = text.charAt(pos - 1) & 0x7F;
                    if (prev == 'C' || prev == 'S') {
                        return new int[] {1, pos - 1};
                    }
                }
                return new int[] {0, pos};
            }
            case 6: {
                if ((charType(ch) & ReciterTables.TYPE_STOP) != 0) {
                    return new int[] {1, pos};
                }
                if (ch == 'H' && pos > 0) {
                    int prev = text.charAt(pos - 1) & 0x7F;
                    if (prev == 'C' || prev == 'S' || prev == 'T') {
                        return new int[] {1, pos - 1};
                    }
                }
                return new int[] {0, pos};
            }
            case 7:
                return new int[] {(ch == 'E' || ch == 'I' || ch == 'Y') ? 1 : 0, pos};
            case 8: {
                int p = pos;
                while (p >= 0 && (charType(text.charAt(p) & 0x7F) & ReciterTables.TYPE_VOICED) != 0) {
                    p -= 1;
                }
                return new int[] {1, p};
            }
            default:
                return new int[] {0, pos};
        }
    }

    /** returns {matched?1:0, newPos}. */
    private static int[] checkSuffixRule(int code, String text, int pos) {
        int tlen = text.length();
        int ch = pos >= tlen ? 0 : text.charAt(pos) & 0x7F;

        switch (code) {
            case 1:
                return new int[] {(charType(ch) & ReciterTables.TYPE_LETTER) == 0 ? 1 : 0, pos + 1};
            case 2:
                return new int[] {(charType(ch) & ReciterTables.TYPE_VOWEL) != 0 ? 1 : 0, pos + 1};
            case 3:
                return new int[] {(charType(ch) & ReciterTables.TYPE_VOICED) != 0 ? 1 : 0, pos + 1};
            case 4:
                return new int[] {(charType(ch) & ReciterTables.TYPE_NASAL) != 0 ? 1 : 0, pos + 1};
            case 5: {
                if ((charType(ch) & ReciterTables.TYPE_SIBILANT) != 0) {
                    return new int[] {1, pos + 1};
                }
                if (ch == 'H' && pos + 1 < tlen) {
                    int nxt = text.charAt(pos + 1) & 0x7F;
                    if (nxt == 'C' || nxt == 'S') {
                        return new int[] {1, pos + 2};
                    }
                }
                return new int[] {0, pos + 1};
            }
            case 6: {
                if ((charType(ch) & ReciterTables.TYPE_STOP) != 0) {
                    return new int[] {1, pos + 1};
                }
                if (ch == 'H' && pos + 1 < tlen) {
                    int nxt = text.charAt(pos + 1) & 0x7F;
                    if (nxt == 'C' || nxt == 'S' || nxt == 'T') {
                        return new int[] {1, pos + 2};
                    }
                }
                return new int[] {0, pos + 1};
            }
            case 7:
                return new int[] {(ch == 'E' || ch == 'I' || ch == 'Y') ? 1 : 0, pos + 1};
            case 8: {
                int p = pos;
                while (p < tlen && (charType(text.charAt(p) & 0x7F) & ReciterTables.TYPE_VOICED) != 0) {
                    p += 1;
                }
                return new int[] {1, p};
            }
            case 9: {
                if (ch == 'I' && pos + 2 < tlen) {
                    if (text.charAt(pos + 1) == 'N' && text.charAt(pos + 2) == 'G') {
                        return new int[] {1, pos + 3};
                    }
                }
                if (ch == 'E' && pos + 1 < tlen) {
                    char n = text.charAt(pos + 1);
                    if (n == 'R' || n == 'S' || n == 'D') {
                        return new int[] {1, pos + 2};
                    }
                    if (n == 'L' && pos + 2 < tlen && text.charAt(pos + 2) == 'Y') {
                        return new int[] {1, pos + 3};
                    }
                    if (n == 'F' && pos + 2 < tlen && text.charAt(pos + 2) == 'U'
                            && pos + 3 < tlen && text.charAt(pos + 3) == 'L') {
                        return new int[] {1, pos + 4};
                    }
                }
                return new int[] {0, pos};
            }
            default:
                return new int[] {0, pos};
        }
    }

    private static String convwordResult;
    private static int convwordPos;

    /** Sets convwordResult / convwordPos; returns true when a rule matched. */
    private static boolean convword(String text, int textPos) {
        convwordResult = null;
        convwordPos = textPos;

        int ch = textPos < text.length() ? text.charAt(textPos) : 0;
        if (ch == 0) {
            return false;
        }

        int idx = ch & 0x7F;
        if ((charType(idx) & ReciterTables.TYPE_LETTER) != 0) {
            idx = idx - 0x40;
        } else {
            idx = 0;
        }
        if (idx < 0 || idx >= 27) {
            idx = 0;
        }

        int ruleStart = rulesForLetter(idx);
        if (ruleStart < 0) {
            return false;
        }

        int r = ruleStart;
        int len = text.length();

        while (r < RULES_LEN) {
            int matchPos = textPos;
            int ri = r;
            boolean matched = true;

            while (ri < RULES_LEN) {
                int rb = rulesAt(ri) & 0x7F;
                boolean isLast = (rulesAt(ri) & 0x80) != 0;

                if (matchPos >= len) {
                    matched = false;
                    break;
                }
                if (rb != (text.charAt(matchPos) & 0x7F)) {
                    matched = false;
                    break;
                }
                matchPos += 1;
                ri += 1;
                if (isLast) {
                    break;
                }
            }

            if (!matched || ri >= RULES_LEN) {
                while (ri < RULES_LEN && rulesAt(ri) != 0) {
                    ri += 1;
                }
                if (ri < RULES_LEN) {
                    ri += 1;
                }
                r = ri;
                continue;
            }

            int prePos = textPos - 1;
            boolean prefixOk = true;

            while (ri < RULES_LEN) {
                int code = rulesAt(ri) & 0x7F;
                boolean isLast = (rulesAt(ri) & 0x80) != 0;
                ri += 1;

                if (code == 0) {
                    // no test
                } else if (code <= 9) {
                    int[] res = checkPrefixRule(code, text, prePos);
                    prePos = res[1];
                    if (res[0] == 0) {
                        prefixOk = false;
                        break;
                    }
                    if (code != 8) {
                        prePos -= 1;
                    }
                } else {
                    if (prePos < 0 || (text.charAt(prePos) & 0x7F) != code) {
                        prefixOk = false;
                        break;
                    }
                    prePos -= 1;
                }

                if (isLast) {
                    break;
                }
            }

            if (!prefixOk) {
                while (ri < RULES_LEN && rulesAt(ri) != 0) {
                    ri += 1;
                }
                if (ri < RULES_LEN) {
                    ri += 1;
                }
                r = ri;
                continue;
            }

            int sufPos = matchPos;
            boolean suffixOk = true;

            while (ri < RULES_LEN) {
                int code = rulesAt(ri) & 0x7F;
                boolean isLast = (rulesAt(ri) & 0x80) != 0;
                ri += 1;

                if (code == 0) {
                    // no test
                } else if (code <= 9) {
                    int[] res = checkSuffixRule(code, text, sufPos);
                    sufPos = res[1];
                    if (res[0] == 0) {
                        suffixOk = false;
                        break;
                    }
                } else {
                    if (sufPos >= len || (text.charAt(sufPos) & 0x7F) != code) {
                        suffixOk = false;
                        break;
                    }
                    sufPos += 1;
                }

                if (isLast) {
                    break;
                }
            }

            if (!suffixOk) {
                while (ri < RULES_LEN && rulesAt(ri) != 0) {
                    ri += 1;
                }
                if (ri < RULES_LEN) {
                    ri += 1;
                }
                r = ri;
                continue;
            }

            StringBuilder out = new StringBuilder();
            while (ri < RULES_LEN && rulesAt(ri) != 0) {
                out.append((char) rulesAt(ri));
                ri += 1;
            }
            if (ri < RULES_LEN) {
                ri += 1;
            }
            convwordResult = out.toString();
            convwordPos = matchPos;
            return true;
        }

        return false;
    }

    static String textToPhonemes(String text) {
        String textMode = ucaseCopy(text);
        StringBuilder result = new StringBuilder();
        int textPos = 0;

        while (textPos < textMode.length()) {
            boolean matched = convword(textMode, textPos);
            if (matched) {
                result.append(convwordResult);
                textPos = convwordPos;
            } else {
                textPos += 1;
            }
        }

        return result.toString();
    }
}

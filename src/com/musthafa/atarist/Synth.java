package com.musthafa.atarist;

import java.util.ArrayList;

/** Phoneme -> speech parameter frames. Faithful port of the add-on's synth.py. */
final class Synth {

    static final int SLOT_END = 0xFFFF;
    static final int MAX_SLOTS = 256;

    private Synth() {
    }

    private static int tb(int ph, int off) {
        return Tables.TABSTART[ph * Tables.PH_ENTRY_SIZE + off];
    }

    static int lookupPhoneme(int c1, int c2) {
        for (int i = 0; i < Tables.NUM_PHONEMES; i++) {
            int base = i * Tables.PH_ENTRY_SIZE;
            if (Tables.TABSTART[base + Tables.PH_NAME1] == (c1 & 0xFF)) {
                int n2 = Tables.TABSTART[base + Tables.PH_NAME2];
                if (n2 == 0x20) {
                    return base;
                }
                if (n2 == (c2 & 0xFF)) {
                    return base;
                }
            }
        }
        return -1;
    }

    static ArrayList<int[]> parsePhonemes(String phonemes) {
        ArrayList<int[]> slots = new ArrayList<int[]>();
        int p = 0;
        int len = phonemes.length();

        while (p < len && slots.size() < MAX_SLOTS - 2) {
            int ch = phonemes.charAt(p);
            p++;

            if (ch >= '1' && ch <= '9') {
                if (!slots.isEmpty()) {
                    slots.get(slots.size() - 1)[1] = ch - '0';
                }
                continue;
            }
            if (ch == '>') {
                if (!slots.isEmpty()) {
                    slots.get(slots.size() - 1)[1] = 0x80;
                }
                continue;
            }
            if (ch == '<') {
                if (!slots.isEmpty()) {
                    slots.get(slots.size() - 1)[1] = 0x40;
                }
                continue;
            }

            if (ch >= 'a' && ch <= 'z') {
                ch -= 0x20;
            }

            int c1 = ch;
            int c2 = p < len ? phonemes.charAt(p) : 0;
            if (c2 >= 'a' && c2 <= 'z') {
                c2 -= 0x20;
            }

            int idx = lookupPhoneme(c1, c2);
            if (idx >= 0) {
                if (Tables.TABSTART[idx + Tables.PH_NAME2] != 0x20 && c2 != 0) {
                    p++;
                }
                slots.add(new int[] {idx, 0, 0});
            } else {
                return null;
            }
        }

        slots.add(new int[] {67 * Tables.PH_ENTRY_SIZE, 0, 0});
        slots.add(new int[] {SLOT_END, 0xFF, 0xFF});
        return slots;
    }

    static void expandPhonemes(ArrayList<int[]> slots) {
        int i = 0;
        while (i < slots.size() && slots.get(i)[0] != SLOT_END) {
            int idx = slots.get(i)[0];
            int ph = idx / Tables.PH_ENTRY_SIZE;

            if (ph >= 0 && ph <= 6) {
                int glidePh;
                if (ph <= 2) {
                    glidePh = 8;
                } else if (ph <= 5) {
                    glidePh = 7;
                } else {
                    glidePh = 11;
                }
                slots.add(i + 1, new int[] {glidePh * Tables.PH_ENTRY_SIZE, slots.get(i)[1], 0});
                i++;
            }

            if (ph >= 68 && ph <= 73) {
                int vowelIdx = (tb(ph, 4) << 8) | tb(ph, 5);
                int consIdx = (tb(ph, 8) << 8) | tb(ph, 9);
                slots.get(i)[0] = vowelIdx;
                slots.add(i + 1, new int[] {consIdx, slots.get(i)[1], 0});
            }

            idx = slots.get(i)[0];
            ph = idx / Tables.PH_ENTRY_SIZE;

            if (ph <= 21) {
                if (i + 1 < slots.size() && slots.get(i + 1)[0] != SLOT_END) {
                    int nextPh = slots.get(i + 1)[0] / Tables.PH_ENTRY_SIZE;
                    if (nextPh <= 21 && ph != 6 && ph != 10 && ph != 11) {
                        slots.add(i + 1, new int[] {40 * Tables.PH_ENTRY_SIZE, 0, 0});
                    }
                }
            }

            if (ph == 41 || ph == 44 || ph == 47) {
                if (i + 1 < slots.size() && slots.get(i + 1)[0] != SLOT_END) {
                    int nextPh = slots.get(i + 1)[0] / Tables.PH_ENTRY_SIZE;
                    if (nextPh >= 63) {
                        slots.get(i)[0] = (ph + 1) * Tables.PH_ENTRY_SIZE;
                    }
                } else {
                    slots.get(i)[0] = (ph + 1) * Tables.PH_ENTRY_SIZE;
                }
            }

            if (ph == 50 || ph == 53 || ph == 56) {
                if (i + 1 < slots.size() && slots.get(i + 1)[0] != SLOT_END) {
                    int nextPh = slots.get(i + 1)[0] / Tables.PH_ENTRY_SIZE;
                    if (nextPh >= 63) {
                        slots.get(i)[0] = (ph + 1) * Tables.PH_ENTRY_SIZE;
                    }
                } else {
                    slots.get(i)[0] = (ph + 1) * Tables.PH_ENTRY_SIZE;
                }
            }

            i++;
        }
    }

    static void propagateStress(ArrayList<int[]> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i)[0] == SLOT_END) {
                break;
            }
            int ph = slots.get(i)[0] / Tables.PH_ENTRY_SIZE;
            if (ph > 21 && ph < 63) {
                if (i + 1 < slots.size() && slots.get(i + 1)[0] != SLOT_END) {
                    int nextPh = slots.get(i + 1)[0] / Tables.PH_ENTRY_SIZE;
                    int stress = slots.get(i + 1)[1];
                    if (nextPh <= 21 && stress > 0 && stress < 0xFF) {
                        slots.get(i)[1] = stress;
                    }
                }
            }
        }
    }

    static void processFlags(ArrayList<int[]> slots) {
        int i = 0;
        while (i < slots.size() && slots.get(i)[0] != SLOT_END) {
            int idx = slots.get(i)[0];
            int ph = idx / Tables.PH_ENTRY_SIZE;
            if (ph < Tables.NUM_PHONEMES) {
                if ((tb(ph, 32) & 0x80) != 0) {
                    slots.add(i + 1, new int[] {idx + Tables.PH_ENTRY_SIZE, slots.get(i)[1], 0});
                }
            }
            i++;
        }
    }

    static void calcDurations(ArrayList<int[]> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i)[0] == SLOT_END) {
                break;
            }
            int ph = slots.get(i)[0] / Tables.PH_ENTRY_SIZE;
            if (ph >= Tables.NUM_PHONEMES) {
                continue;
            }

            int dur = tb(ph, Tables.PH_DUR_MOD);
            int stress = slots.get(i)[1];

            if ((stress & 0x80) != 0) {
                dur += (dur >> 1) + 1;
            } else if ((stress & 0x40) != 0) {
                dur = (dur >> 1) + 1;
            } else if (stress > 0 && stress <= 9) {
                dur = tb(ph, Tables.PH_DUR_BASE);
            }

            slots.get(i)[1] &= 0x3F;
            slots.get(i)[2] = dur;
        }
    }

    static void boostDurations(ArrayList<int[]> slots) {
        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i)[0] == SLOT_END) {
                break;
            }
            int ph = slots.get(i)[0] / Tables.PH_ENTRY_SIZE;
            if (ph >= Tables.NUM_PHONEMES) {
                continue;
            }
            if (ph > 63) {
                for (int j = i - 1; j >= 0; j--) {
                    if (slots.get(j)[0] == SLOT_END) {
                        break;
                    }
                    int prevPh = slots.get(j)[0] / Tables.PH_ENTRY_SIZE;
                    if (prevPh >= Tables.NUM_PHONEMES) {
                        break;
                    }
                    if (prevPh > 63) {
                        break;
                    }
                    if (prevPh <= 21) {
                        break;
                    }
                    int voiced = tb(prevPh, 32) & 0x20;
                    int stop = tb(prevPh, 32) & 0x40;
                    if (voiced == 0 || stop != 0) {
                        slots.get(j)[2] += (slots.get(j)[2] >> 1) + 1;
                    }
                }
            }
        }
    }

    static int scaleFreq(int val) {
        return ((val + 0x10) >> 5) & 0xFF;
    }

    static int scaleAmp(int val) {
        int v = val * 3 - 0x59;
        if (v < 0) {
            v = 0;
        }
        return (v >> 2) & 0xFF;
    }

    static int coarticScale(int value, int mode) {
        if (mode == 0) {
            return 0;
        }
        if (mode == 1) {
            return value >> 1;
        }
        return value;
    }

    static void interpFreqChannel(byte[] spchbuff, int maxFrames, int startFrame, int numFrames,
                                  int startVal, int targetVal, int byteOffset) {
        if (numFrames <= 0) {
            return;
        }
        int step = Math.floorDiv(targetVal - startVal, numFrames);
        int val = startVal + Math.floorDiv(step, 2);
        for (int f = 0; f < numFrames; f++) {
            int pos = startFrame + f;
            if (pos >= 0 && pos < maxFrames) {
                int clamped = Math.max(0, val);
                int scaled = scaleFreq(clamped);
                int fi = pos * Tables.FRAME_SIZE + byteOffset;
                int cur = spchbuff[fi] & 0xFF;
                if (cur == 0) {
                    spchbuff[fi] = (byte) scaled;
                } else if (step > 0 && scaled > cur) {
                    spchbuff[fi] = (byte) scaled;
                } else if (step < 0 && scaled < cur) {
                    spchbuff[fi] = (byte) scaled;
                }
            }
            val += step;
        }
    }

    static void interpAmpChannel(byte[] spchbuff, int maxFrames, int startFrame, int numFrames,
                                 int startVal, int targetVal, int byteOffset) {
        if (numFrames <= 0) {
            return;
        }
        int startFp = startVal << 8;
        int targetFp = targetVal << 8;
        int stepFp = Math.floorDiv(targetFp - startFp, numFrames);
        int valFp = startFp + Math.floorDiv(stepFp, 2);
        for (int f = 0; f < numFrames; f++) {
            int pos = startFrame + f;
            if (pos >= 0 && pos < maxFrames) {
                int raw = valFp >> 8;
                raw = Math.max(0, Math.min(255, raw));
                int scaled = scaleAmp(raw);
                int fi = pos * Tables.FRAME_SIZE + byteOffset;
                int cur = spchbuff[fi] & 0xFF;
                if (cur == 0) {
                    spchbuff[fi] = (byte) scaled;
                } else if (stepFp > 0 && scaled > cur) {
                    spchbuff[fi] = (byte) scaled;
                } else if (stepFp < 0 && scaled < cur) {
                    spchbuff[fi] = (byte) scaled;
                }
            }
            valFp += stepFp;
        }
    }

    static int generateSpeechFrames(ArrayList<int[]> slots, byte[] spchbuff, int maxFrames,
                                    boolean monotone, boolean syllablePitch) {
        int frameIdx = 0;
        int vowelCount = 0;

        int realCount = 0;
        for (int[] s : slots) {
            if (s[0] == SLOT_END) {
                break;
            }
            realCount++;
        }
        if (realCount == 0) {
            return 0;
        }

        int blendA = 0;
        int blendB = 0;
        int[] prevFreq = {0, 0, 0};
        int[] prevAmp = {0, 0, 0};
        int prevVc = 0;

        for (int i = 0; i < realCount; i++) {
            int idx = slots.get(i)[0];
            int ph = idx / Tables.PH_ENTRY_SIZE;
            if (ph >= Tables.NUM_PHONEMES) {
                continue;
            }

            int dur = slots.get(i)[2];
            if (dur <= 0) {
                dur = tb(ph, Tables.PH_DUR_MOD);
            }
            if (dur <= 0) {
                dur = 1;
            }

            int[] targetFreq = {
                (tb(ph, Tables.PH_F1_FREQ_H) << 8) | tb(ph, Tables.PH_F1_FREQ_L),
                (tb(ph, Tables.PH_F2_FREQ_H) << 8) | tb(ph, Tables.PH_F2_FREQ_L),
                (tb(ph, Tables.PH_F3_FREQ_H) << 8) | tb(ph, Tables.PH_F3_FREQ_L),
            };
            int[] targetAmp = {tb(ph, Tables.PH_AMP1), tb(ph, Tables.PH_AMP3), tb(ph, Tables.PH_AMP5)};
            int targetVc = tb(ph, Tables.PH_VOICE_RAW);

            int stress = slots.get(i)[1] & 0x3F;
            int synthCnt;
            if (!monotone && stress > 0 && stress <= 9) {
                int p = 0x42 - stress * 3;
                if (p < 1) {
                    p = 1;
                }
                synthCnt = p;
            } else {
                synthCnt = 0x42;
            }

            if (syllablePitch && ph <= 21) {
                vowelCount++;
                if (vowelCount % 3 == 0) {
                    int p = synthCnt - 4;
                    if (p < 1) {
                        p = 1;
                    }
                    synthCnt = p;
                }
            }

            int blendInA = Math.min(blendA, dur);
            int blendInB = Math.min(blendB, dur);

            for (int ch = 0; ch < 3; ch++) {
                interpFreqChannel(spchbuff, maxFrames, frameIdx, blendInA,
                                  prevFreq[ch], targetFreq[ch], Tables.FR_F1_FREQ + ch * 2);
            }
            for (int ch = 0; ch < 3; ch++) {
                interpAmpChannel(spchbuff, maxFrames, frameIdx, blendInB,
                                 prevAmp[ch], targetAmp[ch], Tables.FR_F1_AMP + ch * 2);
            }
            interpAmpChannel(spchbuff, maxFrames, frameIdx, blendInB,
                             prevVc, targetVc, Tables.FR_VOICE_CTRL);

            int[] curFreq = targetFreq.clone();
            int[] curAmp = targetAmp.clone();
            int curVc = targetVc;

            int[] coarticFreq = curFreq.clone();
            int[] coarticAmp = curAmp.clone();
            int coarticVc = curVc;
            int blendOutA = 0;
            int carryA = 0;
            int blendOutB = 0;
            int carryB = 0;

            if (i + 1 < realCount) {
                int nph = slots.get(i + 1)[0] / Tables.PH_ENTRY_SIZE;
                if (nph < Tables.NUM_PHONEMES) {
                    int curSt = tb(ph, Tables.PH_SYNTH_TYPE);
                    int nxtSt = tb(nph, Tables.PH_SYNTH_TYPE);
                    int domPh;
                    int[] subF;
                    int[] subA;
                    int subVc;

                    if (curSt >= nxtSt) {
                        domPh = ph;
                        subF = new int[] {
                            (tb(nph, Tables.PH_F1_FREQ_H) << 8) | tb(nph, Tables.PH_F1_FREQ_L),
                            (tb(nph, Tables.PH_F2_FREQ_H) << 8) | tb(nph, Tables.PH_F2_FREQ_L),
                            (tb(nph, Tables.PH_F3_FREQ_H) << 8) | tb(nph, Tables.PH_F3_FREQ_L),
                        };
                        subA = new int[] {tb(nph, Tables.PH_AMP1), tb(nph, Tables.PH_AMP3), tb(nph, Tables.PH_AMP5)};
                        subVc = tb(nph, Tables.PH_VOICE_RAW);
                        blendOutA = tb(ph, Tables.PH_COARTIC_B);
                        carryA = tb(ph, Tables.PH_COARTIC_A);
                        blendOutB = tb(ph, Tables.PH_PITCH2);
                        carryB = tb(ph, Tables.PH_PITCH1);
                    } else {
                        domPh = nph;
                        subF = curFreq.clone();
                        subA = new int[] {tb(ph, Tables.PH_AMP1), tb(ph, Tables.PH_AMP3), tb(ph, Tables.PH_AMP5)};
                        subVc = tb(ph, Tables.PH_VOICE_RAW);
                        blendOutA = tb(nph, Tables.PH_COARTIC_A);
                        carryA = tb(nph, Tables.PH_COARTIC_B);
                        blendOutB = tb(nph, Tables.PH_PITCH1);
                        carryB = tb(nph, Tables.PH_PITCH2);
                    }

                    int[] domBw = {
                        (tb(domPh, Tables.PH_F1_BW_H) << 8) | tb(domPh, Tables.PH_F1_BW_L),
                        (tb(domPh, Tables.PH_F2_BW_H) << 8) | tb(domPh, Tables.PH_F2_BW_L),
                        (tb(domPh, Tables.PH_F3_BW_H) << 8) | tb(domPh, Tables.PH_F3_BW_L),
                    };

                    coarticFreq[0] = coarticScale(subF[0], tb(domPh, Tables.PH_VOICING)) + domBw[0];
                    coarticFreq[1] = coarticScale(subF[1], tb(domPh, Tables.PH_VOICING)) + domBw[1];
                    coarticFreq[2] = coarticScale(subF[2], tb(domPh, Tables.PH_ASPIRATION1)) + domBw[2];

                    int blendMode = tb(domPh, Tables.PH_BLEND_MODE);
                    coarticAmp[0] = coarticScale(subA[0], blendMode) + tb(domPh, Tables.PH_AMP2);
                    coarticAmp[1] = coarticScale(subA[1], blendMode) + tb(domPh, Tables.PH_AMP4);
                    coarticAmp[2] = coarticScale(subA[2], blendMode) + tb(domPh, Tables.PH_AMP6);
                    coarticVc = coarticScale(subVc, blendMode) + tb(domPh, Tables.PH_RESERVED2);

                    if (blendOutA > dur) {
                        blendOutA = dur;
                    }
                    if (blendOutB > dur) {
                        blendOutB = dur;
                    }
                }
            }

            int sfStart = frameIdx + blendInA;
            int sfCount = dur - blendInA - blendOutA;
            if (sfCount < 0) {
                sfCount = 0;
            }
            for (int f = 0; f < sfCount; f++) {
                int pos = sfStart + f;
                if (pos >= maxFrames) {
                    break;
                }
                int fi = pos * Tables.FRAME_SIZE;
                spchbuff[fi + Tables.FR_F1_FREQ] = (byte) scaleFreq(curFreq[0]);
                spchbuff[fi + Tables.FR_F2_FREQ] = (byte) scaleFreq(curFreq[1]);
                spchbuff[fi + Tables.FR_F3_FREQ] = (byte) scaleFreq(curFreq[2]);
            }

            int saStart = frameIdx + blendInB;
            int saCount = dur - blendInB - blendOutB;
            if (saCount < 0) {
                saCount = 0;
            }
            for (int f = 0; f < saCount; f++) {
                int pos = saStart + f;
                if (pos >= maxFrames) {
                    break;
                }
                int fi = pos * Tables.FRAME_SIZE;
                spchbuff[fi + Tables.FR_F1_AMP] = (byte) scaleAmp(curAmp[0]);
                spchbuff[fi + Tables.FR_F2_AMP] = (byte) scaleAmp(curAmp[1]);
                spchbuff[fi + Tables.FR_F3_AMP] = (byte) scaleAmp(curAmp[2]);
                spchbuff[fi + Tables.FR_VOICE_CTRL] = (byte) scaleAmp(curVc);
            }

            for (int f = 0; f < dur; f++) {
                int pos = frameIdx + f;
                if (pos >= maxFrames) {
                    break;
                }
                spchbuff[pos * Tables.FRAME_SIZE + Tables.FR_SYNTH_CNT] = (byte) synthCnt;
            }

            int boFreqStart = frameIdx + dur - blendOutA;
            for (int ch = 0; ch < 3; ch++) {
                interpFreqChannel(spchbuff, maxFrames, boFreqStart, blendOutA,
                                  curFreq[ch], coarticFreq[ch], Tables.FR_F1_FREQ + ch * 2);
            }
            int boAmpStart = frameIdx + dur - blendOutB;
            for (int ch = 0; ch < 3; ch++) {
                interpAmpChannel(spchbuff, maxFrames, boAmpStart, blendOutB,
                                 curAmp[ch], coarticAmp[ch], Tables.FR_F1_AMP + ch * 2);
            }
            interpAmpChannel(spchbuff, maxFrames, boAmpStart, blendOutB,
                             curVc, coarticVc, Tables.FR_VOICE_CTRL);

            blendA = carryA;
            blendB = carryB;
            prevFreq = coarticFreq.clone();
            prevAmp = coarticAmp.clone();
            prevVc = coarticVc;

            frameIdx += dur;
        }

        int fi = 0;
        for (int i = 0; i < realCount; i++) {
            if (fi >= frameIdx) {
                break;
            }
            int ph = slots.get(i)[0] / Tables.PH_ENTRY_SIZE;
            if (ph >= Tables.NUM_PHONEMES) {
                continue;
            }
            int dur = slots.get(i)[2];
            if (dur <= 0) {
                dur = tb(ph, Tables.PH_DUR_MOD);
            }
            if (dur <= 0) {
                dur = 1;
            }
            int noise = tb(ph, Tables.PH_VOICE_FLAG2);
            for (int f = 0; f < dur; f++) {
                if (fi >= frameIdx) {
                    break;
                }
                spchbuff[fi * Tables.FRAME_SIZE + Tables.FR_NOISE_PERIOD] = (byte) noise;
                fi++;
            }
        }

        return frameIdx;
    }

    static void applyPitchContour(ArrayList<int[]> slots, byte[] spchbuff, int numFrames) {
        int d0 = 0x42;
        int frameIdx = 0;

        for (int i = 0; i < slots.size(); i++) {
            if (slots.get(i)[0] == SLOT_END) {
                break;
            }
            int ph = slots.get(i)[0] / Tables.PH_ENTRY_SIZE;
            if (ph >= Tables.NUM_PHONEMES) {
                continue;
            }

            int dur = slots.get(i)[2];
            if (dur <= 0) {
                dur = tb(ph, Tables.PH_DUR_MOD);
            }
            if (dur <= 0) {
                dur = 1;
            }

            int stress = slots.get(i)[1] & 0x3F;

            if (ph > 62) {
                int step;
                int maxBack;
                if (ph == 64) {
                    step = 1;
                    maxBack = 20;
                } else if (ph == 66) {
                    step = -1;
                    maxBack = 20;
                } else {
                    step = 1;
                    maxBack = 10;
                }

                int bend = 0;
                for (int f = frameIdx - 1; f >= 0; f--) {
                    if (frameIdx - 1 - f >= maxBack) {
                        break;
                    }
                    bend += step;
                    int fi = f * Tables.FRAME_SIZE + Tables.FR_SYNTH_CNT;
                    int val = (spchbuff[fi] & 0xFF) + bend;
                    val = Math.max(1, Math.min(255, val));
                    spchbuff[fi] = (byte) val;
                }

                for (int f = 0; f < dur; f++) {
                    int pos = frameIdx + f;
                    if (pos >= numFrames) {
                        break;
                    }
                    spchbuff[pos * Tables.FRAME_SIZE + Tables.FR_SYNTH_CNT] = (byte) 0x42;
                }

                d0 = 0x42;
            } else if (stress > 0 && stress <= 9) {
                int p = 0x42 - stress * 3;
                if (p < 1) {
                    p = 1;
                }
                for (int f = 0; f < dur; f++) {
                    int pos = frameIdx + f;
                    if (pos >= numFrames) {
                        break;
                    }
                    spchbuff[pos * Tables.FRAME_SIZE + Tables.FR_SYNTH_CNT] = (byte) p;
                }
                d0 = p;
            } else {
                for (int f = 0; f < dur; f++) {
                    int pos = frameIdx + f;
                    if (pos >= numFrames) {
                        break;
                    }
                    spchbuff[pos * Tables.FRAME_SIZE + Tables.FR_SYNTH_CNT] = (byte) d0;
                    if (d0 < 0x42) {
                        d0 += 1;
                    } else if (d0 > 0x42) {
                        d0 -= 1;
                    }
                }
            }

            frameIdx += dur;
        }
    }

    static byte[] synthGenerateFrames(String phonemes, int rate, int pitch,
                                      boolean monotone, boolean syllablePitch) {
        ArrayList<int[]> slots = parsePhonemes(phonemes);
        if (slots == null) {
            return null;
        }

        expandPhonemes(slots);
        propagateStress(slots);
        processFlags(slots);
        calcDurations(slots);
        boostDurations(slots);

        int maxFrames = Tables.MAX_FRAMES;
        byte[] spchbuff = new byte[maxFrames * Tables.FRAME_SIZE];

        int numFrames = generateSpeechFrames(slots, spchbuff, maxFrames, monotone, syllablePitch);
        if (numFrames <= 0) {
            return null;
        }

        if (!monotone) {
            applyPitchContour(slots, spchbuff, numFrames);
        }

        byte[] out = new byte[numFrames * Tables.FRAME_SIZE];
        System.arraycopy(spchbuff, 0, out, 0, out.length);
        return out;
    }
}

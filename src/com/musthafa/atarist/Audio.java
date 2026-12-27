package com.musthafa.atarist;

/**
 * Frame buffer -> 16-bit PCM at 22050 Hz.
 * Faithful port of the pure-Python renderer in the add-on's audio.py (the
 * numpy path was only an optimisation there; NVDA always runs this one).
 */
final class Audio {

    static final int SAMPLE_RATE = 22050;
    static final double OUTPUT_SCALE = 150.0;

    private static final int[] INTERP_OFFSETS = {
        Tables.FR_SYNTH_CNT, Tables.FR_F1_FREQ, Tables.FR_F1_AMP,
        Tables.FR_F2_FREQ, Tables.FR_F2_AMP, Tables.FR_F3_FREQ, Tables.FR_F3_AMP,
    };
    private static final int[] STEP_OFFSETS = {Tables.FR_VOICE_CTRL, Tables.FR_NOISE_PERIOD};

    private static final int[] YM_DAC = {0, 1, 1, 2, 3, 4, 6, 8, 11, 16, 22, 31, 44, 63, 89, 127};

    private static final int[] REG_ABC = new int[256];
    private static final int[] REG_AB = new int[256];
    private static final byte[] LFSR_BITS;
    private static final int LFSR_LEN;

    static {
        for (int i = 0; i < 256; i++) {
            int base = i * 8;
            int r1 = Tables.SND_REGS[base + 1] & 0xFF;
            int r3 = Tables.SND_REGS[base + 3] & 0xFF;
            int r5 = Tables.SND_REGS[base + 5] & 0xFF;
            REG_ABC[i] = YM_DAC[r1 & 0x0F] + YM_DAC[r3 & 0x0F] + YM_DAC[r5 & 0x0F];
            REG_AB[i] = YM_DAC[r1 & 0x0F] + YM_DAC[r3 & 0x0F];
        }

        int cycleLen = (1 << 17) - 1;
        byte[] bits = new byte[cycleLen];
        int lfsr = 1;
        for (int i = 0; i < cycleLen; i++) {
            int bit = lfsr & 1;
            bits[i] = (byte) bit;
            lfsr >>= 1;
            if (bit != 0) {
                lfsr ^= 0x12000;
            }
        }
        LFSR_BITS = bits;
        LFSR_LEN = bits.length;
    }

    private Audio() {
    }

    static final class FrameBuf {
        final byte[] data;
        final int frames;

        FrameBuf(byte[] data, int frames) {
            this.data = data;
            this.frames = frames;
        }
    }

    static FrameBuf upsampleFrames(byte[] frameData, int numFrames, int factor) {
        if (factor <= 1) {
            return new FrameBuf(frameData, numFrames);
        }

        int newNumFrames = numFrames * factor;
        byte[] newData = new byte[newNumFrames * Tables.FRAME_SIZE];

        for (int i = 0; i < numFrames; i++) {
            int curBase = i * Tables.FRAME_SIZE;
            int nextI = Math.min(i + 1, numFrames - 1);
            int nextBase = nextI * Tables.FRAME_SIZE;

            for (int sub = 0; sub < factor; sub++) {
                double t = (double) sub / (double) factor;
                int outBase = (i * factor + sub) * Tables.FRAME_SIZE;

                for (int k = 0; k < INTERP_OFFSETS.length; k++) {
                    int off = INTERP_OFFSETS[k];
                    int curVal = frameData[curBase + off] & 0xFF;
                    int nxtVal = frameData[nextBase + off] & 0xFF;
                    newData[outBase + off] =
                            (byte) (int) Math.rint(curVal * (1.0 - t) + nxtVal * t);
                }
                for (int k = 0; k < STEP_OFFSETS.length; k++) {
                    int off = STEP_OFFSETS[k];
                    newData[outBase + off] = frameData[curBase + off];
                }
            }
        }

        return new FrameBuf(newData, newNumFrames);
    }

    /** noise bits for each ISR tick; state[0] = lfsr pos, state[1] = noise counter. */
    private static int[] computeNoiseSequence(int nticks, int noisePeriod, int[] state,
                                              double ymTicksPerIsr) {
        int[] noiseBits = new int[nticks];
        int npVal = Math.max(noisePeriod, 1);
        int ymInt = (int) ymTicksPerIsr;
        int nc = state[1];
        int lp = state[0];
        int currentNoise = lp > 0 ? (LFSR_BITS[((lp - 1) % LFSR_LEN)] & 0xFF) : 0;

        for (int t = 0; t < nticks; t++) {
            nc += ymInt;
            int advances = nc / npVal;
            nc = nc % npVal;
            if (advances > 0) {
                lp += advances;
                currentNoise = LFSR_BITS[((lp - 1) % LFSR_LEN)] & 0xFF;
            }
            noiseBits[t] = currentNoise;
        }

        state[0] = lp;
        state[1] = nc;
        return noiseBits;
    }

    static byte[] renderPcm(byte[] spchbuff, int numFrames, int rate, int pitch,
                            int ticksPerFrame, int origTpf) {
        double isrRate = 2457600.0 / (4.0 * pitch);
        int totalTicks = numFrames * ticksPerFrame;
        int numPcm = Math.max(1, (int) (((double) ((long) totalTicks * SAMPLE_RATE)) / isrRate) + 1);
        double ymTicksPerIsr = 2000000.0 / isrRate;
        double tickStep = isrRate / SAMPLE_RATE;

        double[] allTickOutputs = new double[totalTicks];

        int phaseA = 0;
        int phaseB = 0;
        int phaseC = 0;
        int synthDone = 0;
        int[] noiseState = {0, 0};
        int tickOffset = 0;

        int[] ampWave = new int[256];

        for (int fi = 0; fi < numFrames; fi++) {
            int base = fi * Tables.FRAME_SIZE;
            int synthCnt = (spchbuff[base + Tables.FR_SYNTH_CNT] & 0xFF);
            if (synthCnt == 0) {
                synthCnt = 0x42;
            }
            int voiceCtrl = spchbuff[base + Tables.FR_VOICE_CTRL] & 0xFF;
            int noisePeriod = (spchbuff[base + Tables.FR_NOISE_PERIOD] & 0xFF);
            if (noisePeriod == 0) {
                noisePeriod = 1;
            }
            int freqAVal = spchbuff[base + Tables.FR_F1_FREQ] & 0xFF;
            int ampA = (spchbuff[base + Tables.FR_F1_AMP] & 0xFF) & 0x0F;
            int freqBVal = spchbuff[base + Tables.FR_F2_FREQ] & 0xFF;
            int ampB = (spchbuff[base + Tables.FR_F2_AMP] & 0xFF) & 0x0F;
            int freqCVal = spchbuff[base + Tables.FR_F3_FREQ] & 0xFF;
            int ampC = (spchbuff[base + Tables.FR_F3_AMP] & 0xFF) & 0x0F;

            int nticks = ticksPerFrame;
            boolean isVoiced = voiceCtrl == 0;

            int wtABase = ampA * 256;
            int wtBBase = ampB * 256;
            int wtCBase = ampC * 256;

            if (isVoiced) {
                int pa = phaseA;
                int pb = phaseB;
                int pc = phaseC;
                int sd = synthDone;

                for (int t = 0; t < nticks; t++) {
                    sd -= 1;
                    if (sd < 0) {
                        sd = synthCnt;
                        pa = 0;
                        pb = 0;
                        pc = 0;
                    }
                    pa = (pa + freqAVal) & 0xFF;
                    pb = (pb + freqBVal) & 0xFF;
                    pc = (pc + freqCVal) & 0xFF;

                    int wsum = (Tables.WAVE_TABLES[wtABase + pa]
                            + Tables.WAVE_TABLES[wtBBase + pb]
                            + Tables.WAVE_TABLES[wtCBase + pc]) & 0xFF;
                    int out = REG_ABC[wsum];

                    int idx = tickOffset + t;
                    if (idx < totalTicks) {
                        allTickOutputs[idx] = (double) out;
                    }
                }

                phaseA = pa;
                phaseB = pb;
                phaseC = pc;
                synthDone = sd;
            } else {
                int[] noiseBits = computeNoiseSequence(nticks, noisePeriod, noiseState, ymTicksPerIsr);
                int chcVol = voiceCtrl & 0x0F;
                int dacChc = YM_DAC[chcVol];

                int pa = phaseA;
                int pb = phaseB;
                int pc = phaseC;
                for (int t = 0; t < nticks; t++) {
                    pa = (pa + freqAVal) & 0xFF;
                    pb = (pb + freqBVal) & 0xFF;
                    pc = (pc + freqCVal) & 0xFF;

                    int wsum = (Tables.WAVE_TABLES[wtABase + pa]
                            + Tables.WAVE_TABLES[wtBBase + pb]
                            + Tables.WAVE_TABLES[wtCBase + pc]) & 0xFF;
                    int out = REG_AB[wsum] + noiseBits[t] * dacChc;

                    int idx = tickOffset + t;
                    if (idx < totalTicks) {
                        allTickOutputs[idx] = (double) out;
                    }
                }

                phaseA = pa;
                phaseB = pb;
                phaseC = pc;
            }

            tickOffset += nticks;
        }

        double[] pcmFloat = new double[numPcm];
        int maxIdx = totalTicks - 1;
        for (int i = 0; i < numPcm; i++) {
            double pos = i * tickStep;
            if (pos < 0.0) {
                pos = 0.0;
            } else if (pos > maxIdx) {
                pos = maxIdx;
            }
            int il = (int) pos;
            int ih = il < maxIdx ? il + 1 : il;
            double f = pos - il;
            pcmFloat[i] = allTickOutputs[il] * (1.0 - f) + allTickOutputs[ih] * f;
        }

        double dt = 1.0 / SAMPLE_RATE;
        double rc = 1.0 / (6.2832 * 8000.0);
        double alpha = dt / (rc + dt);

        double prev = 0.0;
        for (int i = 0; i < numPcm; i++) {
            prev += alpha * (pcmFloat[i] - prev);
            pcmFloat[i] = prev;
        }

        for (int i = 0; i < numPcm; i++) {
            pcmFloat[i] = pcmFloat[i] * OUTPUT_SCALE;
        }

        double dc = 0.0;
        for (int i = 0; i < numPcm; i++) {
            dc += pcmFloat[i];
        }
        if (numPcm > 0) {
            dc = dc / numPcm;
        }

        double isrRateVal = 2457600.0 / (4.0 * pitch);
        double pcmPerFrame = origTpf * SAMPLE_RATE / isrRateVal;
        int fadeOutSamples = Math.min((int) (pcmPerFrame * 2.5), numPcm / 3);
        fadeOutSamples = Math.max(fadeOutSamples, 132);
        int fadeInSamples = Math.min(132, numPcm / 4);
        int fadeOutStart = numPcm - fadeOutSamples;

        byte[] pcm = new byte[numPcm * 2];
        for (int i = 0; i < numPcm; i++) {
            int v = (int) (pcmFloat[i] - dc);
            if (v < -32768) {
                v = -32768;
            } else if (v > 32767) {
                v = 32767;
            }
            if (fadeInSamples > 0 && i < fadeInSamples) {
                v = (int) (v * (double) i / (double) fadeInSamples);
            } else if (fadeOutSamples > 0 && i >= fadeOutStart) {
                double t = (double) (i - fadeOutStart) / (double) fadeOutSamples;
                double smooth = 1.0 - (3.0 * t * t - 2.0 * t * t * t);
                v = (int) (v * smooth);
            }
            pcm[i * 2] = (byte) (v & 0xFF);
            pcm[i * 2 + 1] = (byte) ((v >> 8) & 0xFF);
        }

        return pcm;
    }

    static byte[] audioRenderPcm(byte[] spchbuff, int numFrames, int rate, int pitch,
                                 int subframeFactor) {
        if (spchbuff == null || spchbuff.length == 0 || numFrames <= 0 || pitch <= 0) {
            return null;
        }

        FrameBuf fb = upsampleFrames(spchbuff, numFrames, subframeFactor);
        int origTpf = Math.max(1, (rate * 0x4D) / pitch);
        int ticksPerFrame = Math.max(1, origTpf / subframeFactor);

        return renderPcm(fb.data, fb.frames, rate, pitch, ticksPerFrame, origTpf);
    }
}

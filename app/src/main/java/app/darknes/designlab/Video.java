package app.darknes.designlab;

import android.graphics.Bitmap;
import android.media.*;
import java.io.FileDescriptor;
import java.nio.ByteBuffer;
import java.util.List;

/** Frames with their own durations to an H.264 MP4. */
final class Video {
    private static final int FPS = 30;

    static void write(FileDescriptor file, List<Bitmap> frames, List<Integer> times, int w, int h) throws Exception {
        MediaFormat f = MediaFormat.createVideoFormat("video/avc", w, h);
        f.setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible);
        f.setInteger(MediaFormat.KEY_BIT_RATE, Math.max(1_500_000, w * h * 8));
        f.setInteger(MediaFormat.KEY_FRAME_RATE, FPS);
        f.setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1);
        MediaCodec codec = MediaCodec.createEncoderByType("video/avc");
        MediaMuxer mux = null;
        try {
            codec.configure(f, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE);
            codec.start();
            mux = new MediaMuxer(file, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4);
            MediaCodec.BufferInfo info = new MediaCodec.BufferInfo();
            int total = 0;
            for (int t : times) total += t;
            int count = Math.max(1, Math.round(total * FPS / 1000f));
            int track = -1, sent = 0, shown = 0, end = times.get(0);
            boolean inputDone = false, done = false;
            int[] px = new int[w * h];
            int loaded = -1;
            long started = System.currentTimeMillis();
            while (!done) {
                if (System.currentTimeMillis() - started > 120_000) throw new IllegalStateException("encoder timeout");
                if (!inputDone) {
                    int in = codec.dequeueInputBuffer(10_000);
                    if (in >= 0) {
                        long pts = sent * 1_000_000L / FPS;
                        if (sent == count) {
                            codec.queueInputBuffer(in, 0, 0, pts, MediaCodec.BUFFER_FLAG_END_OF_STREAM);
                            inputDone = true;
                        } else {
                            while (shown < frames.size() - 1 && sent * 1000L / FPS >= end) end += times.get(++shown);
                            if (loaded != shown) {
                                frames.get(shown).getPixels(px, 0, w, 0, 0, w, h);
                                loaded = shown;
                            }
                            int size = codec.getInputBuffer(in).capacity();
                            fill(codec.getInputImage(in), px, w, h);
                            codec.queueInputBuffer(in, 0, Math.min(size, w * h * 3 / 2), pts, 0);
                            sent++;
                        }
                    }
                }
                int o = codec.dequeueOutputBuffer(info, 10_000);
                if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    track = mux.addTrack(codec.getOutputFormat());
                    mux.start();
                } else if (o >= 0) {
                    ByteBuffer data = codec.getOutputBuffer(o);
                    if (info.size > 0 && track >= 0 && (info.flags & MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0) {
                        data.position(info.offset);
                        data.limit(info.offset + info.size);
                        mux.writeSampleData(track, data, info);
                    }
                    codec.releaseOutputBuffer(o, false);
                    if ((info.flags & MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) done = true;
                }
            }
            mux.stop();
        } finally {
            codec.release();
            if (mux != null) mux.release();
        }
    }

    private static void fill(Image image, int[] px, int w, int h) {
        Image.Plane[] p = image.getPlanes();
        ByteBuffer ys = p[0].getBuffer(), us = p[1].getBuffer(), vs = p[2].getBuffer();
        for (int y = 0; y < h; y++)
            for (int x = 0; x < w; x++) {
                int c = px[y * w + x], r = (c >> 16) & 255, g = (c >> 8) & 255, b = c & 255;
                ys.put(y * p[0].getRowStride() + x * p[0].getPixelStride(), (byte) (((66 * r + 129 * g + 25 * b + 128) >> 8) + 16));
                if ((x & 1) == 0 && (y & 1) == 0) {
                    us.put(y / 2 * p[1].getRowStride() + x / 2 * p[1].getPixelStride(), (byte) (((-38 * r - 74 * g + 112 * b + 128) >> 8) + 128));
                    vs.put(y / 2 * p[2].getRowStride() + x / 2 * p[2].getPixelStride(), (byte) (((112 * r - 94 * g - 18 * b + 128) >> 8) + 128));
                }
            }
    }
}
